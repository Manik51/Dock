package com.pulsemesh.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.pulsemesh.app.MainActivity
import com.pulsemesh.app.R
import com.pulsemesh.app.data.DockLocalStore
import com.pulsemesh.app.location.OfflineGpsTracker
import com.pulsemesh.app.mesh.MeshRelayRouter
import com.pulsemesh.app.mesh.NearbyMeshManager
import com.pulsemesh.app.mesh.ProximityBumpDetector
import com.pulsemesh.app.voice.OfflineAudioEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Always-on foreground service keeping BLE/Wi-Fi Direct mesh,
 * Proximity Bump, Multi-Hop Relay, Offline GPS, and Background Loudspeaker alive.
 */
class BlipForegroundService : Service() {

    companion object {
        private const val CHANNEL_ID = "dock_mesh_channel"
        private const val NOTIFICATION_ID = 1001
        private const val ACTION_START = "com.pulsemesh.app.START_MESH"
        private const val ACTION_STOP = "com.pulsemesh.app.STOP_MESH"

        @Volatile
        var meshManager: NearbyMeshManager? = null
            private set

        @Volatile
        var gpsTracker: OfflineGpsTracker? = null
            private set

        @Volatile
        var audioEngine: OfflineAudioEngine? = null
            private set

        @Volatile
        var relayRouter: MeshRelayRouter? = null
            private set

        @Volatile
        var bumpDetector: ProximityBumpDetector? = null
            private set

        @Volatile
        var localStore: DockLocalStore? = null
            private set

        fun start(context: Context) {
            val intent = Intent(context, BlipForegroundService::class.java).apply {
                action = ACTION_START
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, BlipForegroundService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        if (meshManager == null) meshManager = NearbyMeshManager(applicationContext)
        if (gpsTracker == null) gpsTracker = OfflineGpsTracker(applicationContext)
        if (audioEngine == null) audioEngine = OfflineAudioEngine(applicationContext)
        if (relayRouter == null) relayRouter = MeshRelayRouter()
        if (bumpDetector == null) bumpDetector = ProximityBumpDetector(applicationContext)
        if (localStore == null) localStore = DockLocalStore(applicationContext)

        // Listen for incoming offline packets (Live Loudspeaker Audio + Multi-Hop Relay)
        serviceScope.launch {
            meshManager?.incomingPackets?.collect { pkt ->
                when (pkt.type) {
                    "VOICE" -> audioEngine?.playIncomingFrame(pkt.body, forceSpeaker = true)
                    "RELAY" -> {
                        val processed = relayRouter?.shouldProcessAndRelay(pkt.body)
                        val nextHop = processed?.second
                        if (nextHop != null) {
                            meshManager?.broadcastPacket("RELAY", relayRouter!!.encode(nextHop))
                        }
                    }
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            meshManager?.stopMesh()
            gpsTracker?.stop()
            bumpDetector?.stop()
            audioEngine?.release()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE or
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        meshManager?.startMesh()
        gpsTracker?.start()
        bumpDetector?.start()
        return START_STICKY
    }

    override fun onDestroy() {
        serviceScope.cancel()
        meshManager?.stopMesh()
        gpsTracker?.stop()
        bumpDetector?.stop()
        audioEngine?.release()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Dock Offline Mesh",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps offline Bluetooth, Wi-Fi Direct, and Emergency SOS active"
            }
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_blip_launcher)
            .setContentTitle("Dock · Zero-Network Mesh Active")
            .setContentText("Ready for offline voice, loudspeaker & disaster SOS")
            .setOngoing(true)
            .setContentIntent(pendingIntent)
            .build()
    }
}
