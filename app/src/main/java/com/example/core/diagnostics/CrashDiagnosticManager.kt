package com.example.core.diagnostics

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import com.example.BuildConfig
import java.io.File
import java.io.FileOutputStream
import java.io.PrintWriter
import java.io.StringWriter
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Collections
import java.util.Date
import java.util.IdentityHashMap
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.atomic.AtomicBoolean

data class CrashReportMetadata(
    val fileName: String,
    val lastModifiedMs: Long,
    val sizeBytes: Long,
    val exceptionSummary: String
)

/**
 * Mecanismo interno e temporário de diagnóstico de crashes do AUTOVEX 2.0.
 *
 * - Captura exceções não tratadas de todas as threads via Thread.UncaughtExceptionHandler global.
 * - Registra apenas metadados técnicos (sem dados pessoais, senhas ou conteúdo sensível do usuário).
 * - Grava de forma segura em armazenamento interno privado (filesDir/autovex_crash_diagnostics).
 * - Loga via Log.e com a tag exclusiva "AUTOVEX_CRASH_DIAGNOSTIC".
 * - Preserva e delega obrigatoriamente para o handler original do Android sem silenciar a exceção.
 */
object CrashDiagnosticManager {

    const val LOG_TAG = "AUTOVEX_CRASH_DIAGNOSTIC"
    const val DIAGNOSTICS_DIR_NAME = "autovex_crash_diagnostics"
    const val LATEST_REPORT_FILE_NAME = "last_crash_report.txt"
    const val HISTORY_LOG_FILE_NAME = "crash_history.log"

    private const val MAX_LOGCAT_CHUNK_SIZE = 3400
    private const val MAX_HISTORY_BYTES = 256 * 1024 // 256 KB

    private val installed = AtomicBoolean(false)
    private val fileWriteLock = Any()

    @Volatile
    private var previousDefaultHandler: Thread.UncaughtExceptionHandler? = null

    fun install(context: Context) {
        val appContext = context.applicationContext ?: context
        if (!installed.compareAndSet(false, true)) {
            return
        }
        val currentDefault = Thread.getDefaultUncaughtExceptionHandler()
        if (currentDefault is AutovexUncaughtExceptionHandler) {
            return
        }
        previousDefaultHandler = currentDefault
        Thread.setDefaultUncaughtExceptionHandler(
            AutovexUncaughtExceptionHandler(
                context = appContext,
                previousHandler = currentDefault
            )
        )
    }

    internal fun resetForTesting() {
        if (installed.getAndSet(false)) {
            val current = Thread.getDefaultUncaughtExceptionHandler()
            if (current is AutovexUncaughtExceptionHandler) {
                Thread.setDefaultUncaughtExceptionHandler(previousDefaultHandler)
            }
            previousDefaultHandler = null
        }
    }

    fun getDiagnosticsDir(context: Context): File {
        val base = context.applicationContext?.filesDir ?: context.filesDir
        return File(base, DIAGNOSTICS_DIR_NAME)
    }

    fun getLatestReportFile(context: Context): File {
        return File(getDiagnosticsDir(context), LATEST_REPORT_FILE_NAME)
    }

    fun getHistoryLogFile(context: Context): File {
        return File(getDiagnosticsDir(context), HISTORY_LOG_FILE_NAME)
    }

    fun hasSavedReport(context: Context): Boolean {
        return runCatching {
            val file = getLatestReportFile(context)
            file.exists() && file.isFile && file.length() > 0L
        }.getOrDefault(false)
    }

    fun readLatestReport(context: Context): String? {
        return runCatching {
            val file = getLatestReportFile(context)
            if (file.exists() && file.isFile && file.length() > 0L) {
                file.readText(StandardCharsets.UTF_8)
            } else {
                null
            }
        }.getOrNull()
    }

    fun readFullExportText(context: Context): String? {
        return runCatching {
            val latest = readLatestReport(context) ?: return@runCatching null
            val historyFile = getHistoryLogFile(context)
            if (historyFile.exists() && historyFile.isFile && historyFile.length() > 0L) {
                val historyContent = historyFile.readText(StandardCharsets.UTF_8)
                if (historyContent.length > latest.length + 32) {
                    buildString {
                        append(latest.trimEnd())
                        append("\n\n")
                        append("====================================================================\n")
                        append("HISTORICO DE CRASHES CAPTURADOS (SESSOES RECENTES)\n")
                        append("====================================================================\n\n")
                        append(historyContent)
                    }
                } else {
                    latest
                }
            } else {
                latest
            }
        }.getOrNull()
    }

    fun getLatestReportMetadata(context: Context): CrashReportMetadata? {
        return runCatching {
            val file = getLatestReportFile(context)
            if (!file.exists() || !file.isFile || file.length() <= 0L) {
                return@runCatching null
            }
            val content = file.readText(StandardCharsets.UTF_8)
            val exceptionLine = content.lineSequence()
                .firstOrNull { it.startsWith("Tipo da Excecao:") }
                ?.removePrefix("Tipo da Excecao:")
                ?.trim()
                ?.ifEmpty { "Excecao nao tratada" }
                ?: "Excecao nao tratada"
            val messageLine = content.lineSequence()
                .firstOrNull { it.startsWith("Mensagem:") }
                ?.removePrefix("Mensagem:")
                ?.trim()
                .orEmpty()
            val summary = if (messageLine.isNotEmpty() && messageLine != "(sem mensagem)") {
                "$exceptionLine: $messageLine"
            } else {
                exceptionLine
            }
            CrashReportMetadata(
                fileName = file.name,
                lastModifiedMs = file.lastModified(),
                sizeBytes = file.length(),
                exceptionSummary = summary.take(180)
            )
        }.getOrNull()
    }

    fun suggestExportFileName(timestampMs: Long = System.currentTimeMillis()): String {
        val fmt = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)
        return "autovex_crash_diagnostic_${fmt.format(Date(timestampMs))}.txt"
    }

    fun writeReportToUri(context: Context, destinationUri: Uri): Result<Unit> {
        return runCatching {
            val content = readFullExportText(context)
                ?: throw IllegalStateException("Nenhum relatório de crash disponível para exportar.")
            val outputStream = context.contentResolver.openOutputStream(destinationUri)
                ?: throw IllegalStateException("Não foi possível abrir o destino selecionado.")
            outputStream.use { stream ->
                stream.write(content.toByteArray(StandardCharsets.UTF_8))
                stream.flush()
            }
        }
    }

    fun createShareIntent(context: Context): Intent? {
        return runCatching {
            val latestFile = getLatestReportFile(context)
            if (!latestFile.exists() || latestFile.length() <= 0L) return@runCatching null

            val exportFile = File(getDiagnosticsDir(context), "autovex_crash_report_export.txt")
            val fullText = readFullExportText(context) ?: return@runCatching null
            synchronized(fileWriteLock) {
                writeTextSafely(exportFile, fullText)
            }

            val authority = "${context.packageName}.fileprovider"
            val uri = FileProvider.getUriForFile(context, authority, exportFile)
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "AUTOVEX 2.0 - Relatorio de Diagnostico de Crash")
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            Intent.createChooser(sendIntent, "Exportar relatório de diagnóstico")
        }.getOrNull()
    }

    fun clearReports(context: Context): Boolean {
        return runCatching {
            synchronized(fileWriteLock) {
                val dir = getDiagnosticsDir(context)
                if (!dir.exists()) return@runCatching true
                dir.listFiles()?.forEach { child ->
                    runCatching { child.delete() }
                }
                true
            }
        }.getOrDefault(false)
    }

    fun buildCrashReport(
        context: Context,
        thread: Thread,
        throwable: Throwable,
        timestampMs: Long = System.currentTimeMillis()
    ): String {
        val isoFormatter = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSZ", Locale.US).apply {
            timeZone = TimeZone.getDefault()
        }
        val localFormatter = SimpleDateFormat("dd/MM/yyyy HH:mm:ss.SSS z", Locale.forLanguageTag("pt-BR")).apply {
            timeZone = TimeZone.getDefault()
        }
        val date = Date(timestampMs)

        val versionInfo = resolveAppVersionInfo(context)
        val causeChain = extractCauseChain(throwable)
        val rootCause = causeChain.lastOrNull() ?: throwable
        val fullStackTrace = formatStackTrace(throwable)

        return buildString {
            append("====================================================================\n")
            append("AUTOVEX 2.0 - DIAGNOSTICO INTERNO DE CRASH (TEMPORARIO)\n")
            append("====================================================================\n")
            append("Data/Horario (Local): ").append(localFormatter.format(date)).append('\n')
            append("Data/Horario (ISO):   ").append(isoFormatter.format(date)).append('\n')
            append("Timestamp (EpochMs):  ").append(timestampMs).append('\n')
            append('\n')
            append("[APLICATIVO]\n")
            append("Package Name:         ").append(versionInfo.packageName).append('\n')
            append("Versao do App:        ").append(versionInfo.versionName)
                .append(" (versionCode=").append(versionInfo.versionCode).append(")\n")
            append("Build Type:           ").append(BuildConfig.BUILD_TYPE).append('\n')
            append('\n')
            append("[AMBIENTE ANDROID]\n")
            append("Versao do Android:    Android ").append(Build.VERSION.RELEASE ?: "desconhecida")
                .append(" (API ").append(Build.VERSION.SDK_INT).append(")\n")
            append("Dispositivo:          ").append(Build.MANUFACTURER ?: "desconhecido")
                .append(' ').append(Build.MODEL ?: "desconhecido").append('\n')
            append("ABIs Suportadas:      ").append(Build.SUPPORTED_ABIS?.joinToString(", ").orEmpty()).append('\n')
            append('\n')
            append("[THREAD]\n")
            append("Nome da Thread:       ").append(thread.name).append('\n')
            append("Estado/Daemon/Prio:   ").append(thread.state.name)
                .append(" | daemon=").append(thread.isDaemon)
                .append(" | priority=").append(thread.priority).append('\n')
            append('\n')
            append("[EXCECAO PRINCIPAL]\n")
            append("Tipo da Excecao:      ").append(throwable.javaClass.name).append('\n')
            append("Mensagem:             ").append(throwable.message ?: "(sem mensagem)").append('\n')
            append('\n')
            append("[CAUSA ORIGINAL / ROOT CAUSE]\n")
            append("Tipo da Causa Raiz:   ").append(rootCause.javaClass.name).append('\n')
            append("Mensagem Causa Raiz:  ").append(rootCause.message ?: "(sem mensagem)").append('\n')
            append('\n')
            append("[CADEIA DE EXCECOES ENCADEADAS (").append(causeChain.size).append(")]\n")
            causeChain.forEachIndexed { index, item ->
                append("  #").append(index + 1).append(": ")
                    .append(item.javaClass.name)
                    .append(" -> ")
                    .append(item.message ?: "(sem mensagem)")
                    .append('\n')
                val suppressed = item.suppressed
                if (suppressed != null && suppressed.isNotEmpty()) {
                    suppressed.forEachIndexed { supIdx, sup ->
                        append("      [Suprimida #").append(supIdx + 1).append("] ")
                            .append(sup.javaClass.name)
                            .append(" -> ")
                            .append(sup.message ?: "(sem mensagem)")
                            .append('\n')
                    }
                }
            }
            append('\n')
            append("[STACK TRACE COMPLETA]\n")
            append(fullStackTrace)
            if (!fullStackTrace.endsWith('\n')) {
                append('\n')
            }
            append("====================================================================\n")
        }
    }

    internal fun logReportChunked(
        report: String,
        logger: (String, String) -> Unit = { tag, msg -> Log.e(tag, msg) }
    ) {
        if (report.length <= MAX_LOGCAT_CHUNK_SIZE) {
            logger(LOG_TAG, report)
            return
        }
        val totalChunks = (report.length + MAX_LOGCAT_CHUNK_SIZE - 1) / MAX_LOGCAT_CHUNK_SIZE
        var offset = 0
        var part = 1
        while (offset < report.length) {
            val end = minOf(offset + MAX_LOGCAT_CHUNK_SIZE, report.length)
            val chunk = report.substring(offset, end)
            logger(LOG_TAG, "[Parte $part/$totalChunks]\n$chunk")
            offset = end
            part++
        }
    }

    internal fun persistReportSafely(
        targetDir: File,
        report: String
    ): Boolean {
        return try {
            synchronized(fileWriteLock) {
                if (!targetDir.exists() && !targetDir.mkdirs()) {
                    return false
                }
                val latestFile = File(targetDir, LATEST_REPORT_FILE_NAME)
                val wroteLatest = writeTextSafely(latestFile, report)

                val historyFile = File(targetDir, HISTORY_LOG_FILE_NAME)
                appendToRollingHistorySafely(historyFile, report)

                wroteLatest
            }
        } catch (_: Throwable) {
            false
        }
    }

    private fun writeTextSafely(targetFile: File, content: String): Boolean {
        val bytes = content.toByteArray(StandardCharsets.UTF_8)
        val parent = targetFile.parentFile ?: return false
        if (!parent.exists() && !parent.mkdirs()) return false

        val tempFile = File(parent, "${targetFile.name}.tmp")
        return try {
            FileOutputStream(tempFile, false).use { fos ->
                fos.write(bytes)
                fos.flush()
                runCatching { fos.fd.sync() }
            }
            if (targetFile.exists()) {
                runCatching { targetFile.delete() }
            }
            if (tempFile.renameTo(targetFile)) {
                true
            } else {
                // Fallback direto caso rename falhe em algum sistema de arquivos
                FileOutputStream(targetFile, false).use { fos ->
                    fos.write(bytes)
                    fos.flush()
                    runCatching { fos.fd.sync() }
                }
                runCatching { tempFile.delete() }
                true
            }
        } catch (_: Throwable) {
            runCatching { tempFile.delete() }
            false
        }
    }

    private fun appendToRollingHistorySafely(historyFile: File, report: String) {
        try {
            val entryBytes = "$report\n".toByteArray(StandardCharsets.UTF_8)
            val existing = if (historyFile.exists() && historyFile.isFile) {
                historyFile.readBytes()
            } else {
                ByteArray(0)
            }
            val combined = ByteArray(existing.size + entryBytes.size)
            System.arraycopy(existing, 0, combined, 0, existing.size)
            System.arraycopy(entryBytes, 0, combined, existing.size, entryBytes.size)

            val bounded = if (combined.size > MAX_HISTORY_BYTES) {
                val startOffset = combined.size - MAX_HISTORY_BYTES
                combined.copyOfRange(startOffset, combined.size)
            } else {
                combined
            }
            FileOutputStream(historyFile, false).use { fos ->
                fos.write(bounded)
                fos.flush()
                runCatching { fos.fd.sync() }
            }
        } catch (_: Throwable) {
            // Falha no histórico acumulado nunca deve impedir o salvamento principal ou o repasse da exceção
        }
    }

    private fun extractCauseChain(throwable: Throwable): List<Throwable> {
        val chain = mutableListOf<Throwable>()
        val visited = Collections.newSetFromMap(IdentityHashMap<Throwable, Boolean>())
        var current: Throwable? = throwable
        while (current != null && visited.add(current)) {
            chain.add(current)
            current = current.cause
        }
        return chain
    }

    private fun formatStackTrace(throwable: Throwable): String {
        val sw = StringWriter()
        val pw = PrintWriter(sw)
        throwable.printStackTrace(pw)
        pw.flush()
        return sw.toString()
    }

    private data class AppVersionInfo(
        val packageName: String,
        val versionName: String,
        val versionCode: Long
    )

    private fun resolveAppVersionInfo(context: Context): AppVersionInfo {
        return try {
            val pkgName = context.packageName ?: BuildConfig.APPLICATION_ID
            val packageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    pkgName,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(pkgName, 0)
            }
            AppVersionInfo(
                packageName = pkgName,
                versionName = packageInfo.versionName ?: BuildConfig.VERSION_NAME,
                versionCode = PackageInfoCompat.getLongVersionCode(packageInfo)
            )
        } catch (_: Throwable) {
            AppVersionInfo(
                packageName = BuildConfig.APPLICATION_ID,
                versionName = BuildConfig.VERSION_NAME,
                versionCode = BuildConfig.VERSION_CODE.toLong()
            )
        }
    }

    internal class AutovexUncaughtExceptionHandler(
        private val context: Context,
        private val previousHandler: Thread.UncaughtExceptionHandler?,
        private val directoryProvider: () -> File = { getDiagnosticsDir(context) },
        private val logger: (String, String) -> Unit = { tag, msg -> Log.e(tag, msg) },
        private val clockMs: () -> Long = { System.currentTimeMillis() }
    ) : Thread.UncaughtExceptionHandler {

        private val handlingOnCurrentThread = ThreadLocal<Boolean>()

        override fun uncaughtException(thread: Thread, throwable: Throwable) {
            if (handlingOnCurrentThread.get() == true) {
                previousHandler?.uncaughtException(thread, throwable)
                return
            }
            handlingOnCurrentThread.set(true)
            try {
                val report = try {
                    buildCrashReport(
                        context = context,
                        thread = thread,
                        throwable = throwable,
                        timestampMs = clockMs()
                    )
                } catch (buildError: Throwable) {
                    "AUTOVEX_CRASH_DIAGNOSTIC - Falha ao montar relatorio completo: ${buildError.javaClass.name}: ${buildError.message}\n" +
                        "Excecao original: ${throwable.javaClass.name}: ${throwable.message}"
                }

                try {
                    logReportChunked(report, logger)
                } catch (_: Throwable) {
                    // Nunca interrompe gravação em arquivo nem delegação ao handler original
                }

                try {
                    persistReportSafely(directoryProvider(), report)
                } catch (_: Throwable) {
                    // Falha de I/O nunca silencia o crash original
                }
            } finally {
                handlingOnCurrentThread.set(false)
                // Preserva integralmente o comportamento padrão do Android / handler anterior
                previousHandler?.uncaughtException(thread, throwable)
            }
        }
    }
}
