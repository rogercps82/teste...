package com.example.features.trips.gps

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.AutovexApplication
import com.example.MainActivity
import com.example.R

class TripGpsTrackingService : Service(), LocationListener {

    private var locationManager: LocationManager? = null
    private var isListening = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopTrackingAndSelf()
            return START_NOT_STICKY
        }

        if (!hasLocationPermission()) {
            stopSelf()
            return START_NOT_STICKY
        }

        val notification = buildNotification()
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceCompat.startForeground(
                    this,
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (_: SecurityException) {
            stopSelf()
            return START_NOT_STICKY
        } catch (_: Exception) {
            stopSelf()
            return START_NOT_STICKY
        }

        registerGpsUpdates()
        return START_STICKY
    }

    override fun onDestroy() {
        unregisterGpsUpdates()
        super.onDestroy()
    }

    @SuppressLint("MissingPermission")
    private fun registerGpsUpdates() {
        if (isListening || !hasLocationPermission()) return
        val lm = getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return
        locationManager = lm
        if (!runCatching { lm.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false)) {
            (application as? AutovexApplication)?.tripGpsTrackingCoordinator?.onProviderStateChanged()
            return
        }
        runCatching {
            lm.requestLocationUpdates(
                LocationManager.GPS_PROVIDER,
                MIN_UPDATE_INTERVAL_MS,
                MIN_UPDATE_DISTANCE_M,
                this,
                Looper.getMainLooper()
            )
            isListening = true
        }
    }

    private fun unregisterGpsUpdates() {
        if (isListening) {
            runCatching { locationManager?.removeUpdates(this) }
            isListening = false
        }
    }

    private fun stopTrackingAndSelf() {
        unregisterGpsUpdates()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onLocationChanged(location: Location) {
        (application as? AutovexApplication)?.tripGpsTrackingCoordinator?.onLocationUpdate(location)
    }

    override fun onProviderEnabled(provider: String) {
        if (provider == LocationManager.GPS_PROVIDER) {
            (application as? AutovexApplication)?.tripGpsTrackingCoordinator?.onProviderStateChanged()
            registerGpsUpdates()
        }
    }

    override fun onProviderDisabled(provider: String) {
        if (provider == LocationManager.GPS_PROVIDER) {
            (application as? AutovexApplication)?.tripGpsTrackingCoordinator?.onProviderStateChanged()
        }
    }

    @Deprecated("Required for older Android callbacks")
    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {
    }

    private fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    private fun ensureChannel() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Telemetria GPS do Deslocamento",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Acompanhamento de velocidade e distância via GPS durante deslocamento ativo."
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("AUTOVEX • Trip Performance ativo")
            .setContentText("Acompanhando velocidade e distância do deslocamento via GPS.")
            .setOngoing(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_NAVIGATION)
            .setContentIntent(pendingIntent)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "autovex_trip_gps_channel"
        private const val NOTIFICATION_ID = 2042
        private const val MIN_UPDATE_INTERVAL_MS = 1_500L
        private const val MIN_UPDATE_DISTANCE_M = 0f
        const val ACTION_START = "com.example.features.trips.gps.START"
        const val ACTION_STOP = "com.example.features.trips.gps.STOP"

        fun start(context: Context) {
            val intent = Intent(context, TripGpsTrackingService::class.java).apply {
                action = ACTION_START
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, TripGpsTrackingService::class.java).apply {
                action = ACTION_STOP
            }
            context.stopService(intent)
        }
    }
}
