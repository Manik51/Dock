package com.pulsemesh.app.ui.components

import android.Manifest
import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import com.google.android.gms.common.api.ResolvableApiException
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.LocationSettingsRequest
import com.google.android.gms.location.Priority
import com.pulsemesh.app.service.BlipForegroundService
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.pulsemesh.app.ui.theme.PulseColors
import com.pulsemesh.app.ui.theme.PulseTelemetryType
import com.pulsemesh.app.ui.theme.PulseTypography

/** Only the permissions the mesh really needs. Nothing extra blocks startup. */
fun requiredMeshPermissions(): Array<String> {
    val list = mutableListOf(
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION,
        Manifest.permission.RECORD_AUDIO
    )
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        list += Manifest.permission.BLUETOOTH_SCAN
        list += Manifest.permission.BLUETOOTH_ADVERTISE
        list += Manifest.permission.BLUETOOTH_CONNECT
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        list += Manifest.permission.NEARBY_WIFI_DEVICES
    }
    return list.toTypedArray()
}

/** Nice-to-have permissions: requested together, but denial does not block the mesh. */
fun optionalMeshPermissions(): List<String> =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        listOf(Manifest.permission.POST_NOTIFICATIONS)
    } else emptyList()

fun hasAllMeshPermissions(context: Context): Boolean =
    requiredMeshPermissions().all {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }

@Composable
fun MeshPermissionGate(
    onPermissionsGranted: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(hasAllMeshPermissions(context)) }
    var askedOnce by remember { mutableStateOf(false) }

    val btEnableLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            BlipForegroundService.meshManager?.restartScan()
        }
    }

    val locationResolutionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            BlipForegroundService.gpsTracker?.start()
        }
    }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        granted = hasAllMeshPermissions(context)
        if (granted) {
            onPermissionsGranted()
        }
    }

    LaunchedEffect(granted) {
        if (granted) {
            onPermissionsGranted()
            // Prompt the official in-app Android "Turn on device location?" dialog if GPS is OFF
            val req = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 2000L).build()
            val settingsReq = LocationSettingsRequest.Builder()
                .addLocationRequest(req)
                .setAlwaysShow(true)
                .build()
            LocationServices.getSettingsClient(context)
                .checkLocationSettings(settingsReq)
                .addOnSuccessListener {
                    BlipForegroundService.gpsTracker?.start()
                }
                .addOnFailureListener { ex ->
                    if (ex is ResolvableApiException) {
                        runCatching {
                            locationResolutionLauncher.launch(
                                IntentSenderRequest.Builder(ex.resolution).build()
                            )
                        }
                    } else {
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    }
                }

            // Prompt Bluetooth Enable if Bluetooth is currently OFF
            val btAdapter = (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
            if (btAdapter != null && !btAdapter.isEnabled) {
                runCatching {
                    btEnableLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
                }
            }
        }
    }

    if (!granted) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Color(0xD806070B))
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            LiquidGlassCard(
                shape = RoundedCornerShape(26.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "ENABLE OFFLINE MESH",
                        style = PulseTelemetryType.Badge,
                        color = PulseColors.IceCyan
                    )
                    Text(
                        text = "Allow Nearby, GPS & Mic",
                        style = PulseTypography.headlineMedium,
                        color = Color.White
                    )
                    Text(
                        text = "Dock uses Bluetooth & Wi-Fi Direct to connect with nearby friends without SIM or internet, GPS for your live map dot, and Mic for live voice calls and voice notes.",
                        style = PulseTypography.bodyMedium,
                        color = PulseColors.TextSecondary
                    )
                    if (askedOnce && !granted) {
                        Text(
                            text = "Some permissions were denied. Allow them in phone settings to start the mesh.",
                            style = PulseTypography.bodyMedium,
                            color = PulseColors.Amber
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    TactileButton(
                        text = "Allow & Start Mesh",
                        onClick = {
                            askedOnce = true
                            val all = requiredMeshPermissions().toList() + optionalMeshPermissions()
                            launcher.launch(all.toTypedArray())
                        },
                        modifier = Modifier.fillMaxWidth(),
                        height = 48.dp,
                        backgroundColor = PulseColors.IceCyan,
                        contentColor = PulseColors.ObsidianBg,
                        borderColor = Color.White
                    )
                    TactileButton(
                        text = "Open App Settings",
                        onClick = {
                            runCatching {
                                val intent = Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    android.net.Uri.parse("package:${context.packageName}")
                                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                context.startActivity(intent)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        height = 42.dp
                    )
                }
            }
        }
    }
}
