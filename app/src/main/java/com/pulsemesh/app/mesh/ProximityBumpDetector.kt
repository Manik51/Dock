package com.pulsemesh.app.mesh

import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

data class ProximityBumpEvent(
    val deviceAddress: String,
    val rssiDbm: Int
)

/**
 * Detects when another Dock phone is brought within ~20 cm (RSSI >= -42 dBm)
 * and triggers an immediate haptic bump + NameDrop pairing event.
 */
class ProximityBumpDetector(private val context: Context) {

    companion object {
        private const val BUMP_RSSI_THRESHOLD = -42
        private const val COOLDOWN_MS = 8000L
    }

    private val bluetoothManager =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private var isScanning = false
    private var lastBumpAt = 0L

    private val _bumpEvents = MutableSharedFlow<ProximityBumpEvent>(extraBufferCapacity = 8)
    val bumpEvents: SharedFlow<ProximityBumpEvent> = _bumpEvents.asSharedFlow()

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val rssi = result.rssi
            val now = System.currentTimeMillis()
            val deviceName = runCatching {
                result.scanRecord?.deviceName ?: result.device?.name
            }.getOrNull()
            // Only react to other Dock phones, not to headphones or other BLE gadgets.
            val isDockPeer = deviceName != null &&
                (deviceName.contains("Dock", ignoreCase = true) || deviceName.contains("BLIP", ignoreCase = true))
            if (isDockPeer && rssi >= BUMP_RSSI_THRESHOLD && (now - lastBumpAt) > COOLDOWN_MS) {
                lastBumpAt = now
                triggerHaptic()
                _bumpEvents.tryEmit(
                    ProximityBumpEvent(
                        deviceAddress = result.device?.address ?: "DOCK-PEER",
                        rssiDbm = rssi
                    )
                )
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun start() {
        if (isScanning) return
        val scanner = bluetoothManager?.adapter?.bluetoothLeScanner ?: return
        try {
            val settings = ScanSettings.Builder()
                .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
                .build()
            scanner.startScan(null, settings, scanCallback)
            isScanning = true
        } catch (_: SecurityException) {
        } catch (_: Exception) {
        }
    }

    @SuppressLint("MissingPermission")
    fun stop() {
        if (!isScanning) return
        try {
            bluetoothManager?.adapter?.bluetoothLeScanner?.stopScan(scanCallback)
        } catch (_: Exception) {
        } finally {
            isScanning = false
        }
    }

    private fun triggerHaptic() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator?.vibrate(
                    VibrationEffect.createOneShot(45, VibrationEffect.DEFAULT_AMPLITUDE)
                )
            } else {
                @Suppress("DEPRECATION")
                val v = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    v?.vibrate(VibrationEffect.createOneShot(45, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    v?.vibrate(45)
                }
            }
        } catch (_: Exception) {
        }
    }
}
