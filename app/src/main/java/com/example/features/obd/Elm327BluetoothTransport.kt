package com.example.features.obd

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.UUID

interface ObdTransportSession {
    val isConnected: Boolean
    suspend fun sendCommand(command: String, timeoutMs: Long = 2_000L): String

    /** Dedicated destructive operation; unsupported transports remain fail-closed by default. */
    suspend fun sendClearDtcCommand(timeoutMs: Long = 4_000L): String {
        throw UnsupportedOperationException("Este adaptador não oferece limpeza de códigos de falha.")
    }

    fun close()
}

interface ObdBluetoothGateway {
    fun isBluetoothSupported(): Boolean
    fun isBluetoothEnabled(): Boolean
    fun hasConnectPermission(): Boolean
    fun hasScanPermission(): Boolean
    fun getPairedDevices(): List<ObdBluetoothDeviceItem>
    fun startDiscovery(
        onDeviceFound: (ObdBluetoothDeviceItem) -> Unit,
        onFinished: () -> Unit
    ): Boolean

    fun stopDiscovery()
    suspend fun openSession(deviceAddress: String): Result<ObdTransportSession>
    fun release()
}

/**
 * Gerenciador Bluetooth Classic (RFCOMM / SPP) compatível com adaptadores ELM327 v1.5/v2.1
 * no Android 11 (Moto E20) e Android 12–16 (API 31+).
 *
 * Não utiliza internet nem comandos destrutivos.
 */
class AndroidBluetoothObdManager(
    private val context: Context
) : ObdBluetoothGateway {

    companion object {
        val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

        private val LIKELY_OBD_KEYWORDS = listOf(
            "OBD", "ELM", "VGATE", "KONNWEI", "VEEPEAK", "V-LINK", "VLINK",
            "ICAR", "SCAN", "AUTOVEX", "BTE", "IOS-VLINK", "NEXLINK", "TONWON"
        )

        fun isLikelyObdName(name: String?): Boolean {
            val upper = name?.uppercase(Locale.US).orEmpty()
            return LIKELY_OBD_KEYWORDS.any { upper.contains(it) }
        }
    }

    private val bluetoothManager: BluetoothManager? =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val adapter: BluetoothAdapter? get() = bluetoothManager?.adapter

    private var discoveryReceiver: BroadcastReceiver? = null
    private var receiverRegistered = false

    override fun isBluetoothSupported(): Boolean = adapter != null

    override fun isBluetoothEnabled(): Boolean = adapter?.isEnabled == true

    override fun hasConnectPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    override fun hasScanPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_SCAN
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            // Android 11 e anteriores exigem ACCESS_FINE_LOCATION para BluetoothAdapter.startDiscovery()
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.BLUETOOTH_ADMIN
                ) == PackageManager.PERMISSION_GRANTED
        }
    }

    @SuppressLint("MissingPermission")
    override fun getPairedDevices(): List<ObdBluetoothDeviceItem> {
        val btAdapter = adapter ?: return emptyList()
        if (!hasConnectPermission()) return emptyList()
        return try {
            btAdapter.bondedDevices
                ?.mapNotNull { dev -> dev.toItem(isPaired = true) }
                ?.sortedWith(
                    compareByDescending<ObdBluetoothDeviceItem> { it.isLikelyObdAdapter }
                        .thenBy { it.name.lowercase(Locale.getDefault()) }
                )
                .orEmpty()
        } catch (_: SecurityException) {
            emptyList()
        }
    }

    @SuppressLint("MissingPermission")
    override fun startDiscovery(
        onDeviceFound: (ObdBluetoothDeviceItem) -> Unit,
        onFinished: () -> Unit
    ): Boolean {
        val btAdapter = adapter ?: return false
        if (!btAdapter.isEnabled || !hasScanPermission()) return false

        stopDiscovery()

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                when (intent?.action) {
                    BluetoothDevice.ACTION_FOUND -> {
                        val device: BluetoothDevice? =
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                intent.getParcelableExtra(
                                    BluetoothDevice.EXTRA_DEVICE,
                                    BluetoothDevice::class.java
                                )
                            } else {
                                @Suppress("DEPRECATION")
                                intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                            }
                        device?.toItem(isPaired = false)?.let(onDeviceFound)
                    }
                    BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                        unregisterDiscoveryReceiver()
                        onFinished()
                    }
                }
            }
        }

        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_FOUND)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("UnspecifiedRegisterReceiverFlag")
                context.registerReceiver(receiver, filter)
            }
            discoveryReceiver = receiver
            receiverRegistered = true

            if (btAdapter.isDiscovering) {
                btAdapter.cancelDiscovery()
            }
            val started = btAdapter.startDiscovery()
            if (!started) {
                unregisterDiscoveryReceiver()
            }
            return started
        } catch (_: SecurityException) {
            unregisterDiscoveryReceiver()
            return false
        } catch (_: Exception) {
            unregisterDiscoveryReceiver()
            return false
        }
    }

    @SuppressLint("MissingPermission")
    override fun stopDiscovery() {
        val btAdapter = adapter
        if (btAdapter != null && hasScanPermission()) {
            try {
                if (btAdapter.isDiscovering) {
                    btAdapter.cancelDiscovery()
                }
            } catch (_: SecurityException) {
            }
        }
        unregisterDiscoveryReceiver()
    }

    @SuppressLint("MissingPermission")
    override suspend fun openSession(deviceAddress: String): Result<ObdTransportSession> =
        withContext(Dispatchers.IO) {
            val btAdapter = adapter
                ?: return@withContext Result.failure(IllegalStateException("Bluetooth não disponível neste dispositivo."))
            if (!btAdapter.isEnabled) {
                return@withContext Result.failure(IllegalStateException("Bluetooth desativado. Ative o Bluetooth para conectar."))
            }
            if (!hasConnectPermission()) {
                return@withContext Result.failure(SecurityException("Permissão Bluetooth necessária para conectar."))
            }

            try {
                if (hasScanPermission() && btAdapter.isDiscovering) {
                    btAdapter.cancelDiscovery()
                }
            } catch (_: SecurityException) {
            }

            val remoteDevice = try {
                btAdapter.getRemoteDevice(deviceAddress)
            } catch (e: IllegalArgumentException) {
                return@withContext Result.failure(IllegalArgumentException("Endereço Bluetooth inválido: $deviceAddress", e))
            }

            var socket: BluetoothSocket? = null
            try {
                socket = remoteDevice.createRfcommSocketToServiceRecord(SPP_UUID)
                socket.connect()
                return@withContext Result.success(AndroidBluetoothSocketSession(socket))
            } catch (primaryEx: IOException) {
                runCatching { socket?.close() }
                // Fallback clássico para clones ELM327 que não anunciam SDP SPP corretamente no Android
                try {
                    val fallbackMethod = remoteDevice.javaClass.getMethod(
                        "createRfcommSocket",
                        Int::class.javaPrimitiveType
                    )
                    val fallbackSocket = fallbackMethod.invoke(remoteDevice, 1) as BluetoothSocket
                    fallbackSocket.connect()
                    return@withContext Result.success(AndroidBluetoothSocketSession(fallbackSocket))
                } catch (fallbackEx: Exception) {
                    return@withContext Result.failure(
                        IOException(
                            "Falha na conexão RFCOMM/SPP com ELM327. Verifique se o adaptador está ligado no conector OBD2 e se é Bluetooth Clássico (não apenas BLE).",
                            fallbackEx
                        )
                    )
                }
            } catch (secEx: SecurityException) {
                runCatching { socket?.close() }
                return@withContext Result.failure(secEx)
            } catch (ex: Exception) {
                runCatching { socket?.close() }
                return@withContext Result.failure(ex)
            }
        }

    override fun release() {
        stopDiscovery()
    }

    private fun unregisterDiscoveryReceiver() {
        val receiver = discoveryReceiver
        if (receiverRegistered && receiver != null) {
            runCatching { context.unregisterReceiver(receiver) }
        }
        discoveryReceiver = null
        receiverRegistered = false
    }

    @SuppressLint("MissingPermission")
    private fun BluetoothDevice.toItem(isPaired: Boolean): ObdBluetoothDeviceItem? {
        val addr = address?.takeIf { it.isNotBlank() } ?: return null
        val devName = try {
            name?.takeIf { it.isNotBlank() }
        } catch (_: SecurityException) {
            null
        } ?: "Dispositivo Bluetooth ($addr)"
        return ObdBluetoothDeviceItem(
            name = devName,
            address = addr,
            isPaired = isPaired || bondState == BluetoothDevice.BOND_BONDED,
            isLikelyObdAdapter = isLikelyObdName(devName)
        )
    }
}

private class AndroidBluetoothSocketSession(
    private val socket: BluetoothSocket
) : ObdTransportSession {

    private val input: InputStream = socket.inputStream
    private val output: OutputStream = socket.outputStream
    private val mutex = Mutex()

    @Volatile
    private var closed = false

    override val isConnected: Boolean
        get() = !closed && socket.isConnected

    override suspend fun sendCommand(command: String, timeoutMs: Long): String =
        sendCommandInternal(
            safeCommand = Elm327ProtocolEngine.assertReadOnlyCommand(command),
            timeoutMs = timeoutMs
        )

    override suspend fun sendClearDtcCommand(timeoutMs: Long): String =
        sendCommandInternal(
            safeCommand = Elm327ProtocolEngine.assertClearDtcCommand("04"),
            timeoutMs = timeoutMs
        )

    private suspend fun sendCommandInternal(
        safeCommand: String,
        timeoutMs: Long
    ): String = withContext(Dispatchers.IO) {
            mutex.withLock {
                if (!isConnected) {
                    throw IOException("Conexão Bluetooth ELM327 encerrada.")
                }

                // Descarta resíduos antigos no buffer antes de enviar novo comando
                while (input.available() > 0) {
                    input.read()
                }

                output.write("$safeCommand\r".toByteArray(StandardCharsets.US_ASCII))
                output.flush()

                val buffer = StringBuilder(64)
                val deadline = System.currentTimeMillis() + timeoutMs.coerceAtLeast(350L)
                while (System.currentTimeMillis() < deadline && !closed) {
                    val avail = input.available()
                    if (avail > 0) {
                        val b = input.read()
                        if (b == -1) {
                            throw IOException("Canal Bluetooth fechado pelo adaptador ELM327.")
                        }
                        val ch = b.toChar()
                        if (ch == '>') {
                            break
                        }
                        if (ch != '\u0000') {
                            buffer.append(ch)
                        }
                    } else {
                        Thread.sleep(15L)
                    }
                }
                buffer.toString()
            }
        }

    override fun close() {
        closed = true
        runCatching { input.close() }
        runCatching { output.close() }
        runCatching { socket.close() }
    }
}
