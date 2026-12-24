package com.pulsemesh.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import com.pulsemesh.app.data.UserProfile
import com.pulsemesh.app.model.FriendRequest
import com.pulsemesh.app.model.MockMeshData
import com.pulsemesh.app.ui.components.HairlineHorizontalDivider
import com.pulsemesh.app.ui.components.LiquidGlassCard
import com.pulsemesh.app.ui.components.SegmentedSwitch
import com.pulsemesh.app.ui.components.StatusDot
import com.pulsemesh.app.ui.components.TactileButton
import com.pulsemesh.app.ui.theme.PulseColors
import com.pulsemesh.app.ui.theme.PulseTelemetryType
import com.pulsemesh.app.ui.theme.PulseTypography

enum class DropInConsentMode(val label: String) {
    ALLOW("Allow Friends"),
    QUIET("Ask First")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    userProfile: UserProfile = UserProfile(),
    friendRequests: List<FriendRequest>,
    dropInMode: DropInConsentMode,
    onChangeDropInMode: (DropInConsentMode) -> Unit,
    onAcceptRequest: (String) -> Unit,
    onRejectRequest: (String) -> Unit,
    onUpdatePhotoUri: (String) -> Unit = {},
    onQrScanned: (String) -> Unit = {},
    onSimulateQrScan: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var showEnlargedQr by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let { onUpdatePhotoUri(it.toString()) }
    }

    val qrScannerLauncher = rememberLauncherForActivityResult(
        contract = ScanContract()
    ) { result ->
        val contents = result.contents
        if (!contents.isNullOrBlank()) {
            onQrScanned(contents)
        }
    }

    fun launchQrScanner() {
        val options = ScanOptions().apply {
            setDesiredBarcodeFormats(ScanOptions.QR_CODE)
            setPrompt("Point camera at friend's Dock QR")
            setBeepEnabled(true)
            setOrientationLocked(false)
        }
        qrScannerLauncher.launch(options)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) launchQrScanner()
    }

    val profileBitmap = remember(userProfile.photoUri) {
        val uriStr = userProfile.photoUri
        if (uriStr.isNullOrBlank()) null
        else runCatching {
            context.contentResolver.openInputStream(Uri.parse(uriStr))?.use { stream ->
                BitmapFactory.decodeStream(stream)
            }
        }.getOrNull()
    }

    val qrPayload = "DOCK|${userProfile.name.ifBlank { "Dock User" }}|${userProfile.publicId}"
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color(0xEC111827),
        contentColor = PulseColors.TextPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, PulseColors.GlassSpecular, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .verticalScroll(rememberScrollState())
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Profile, QR & Safety",
                    style = PulseTypography.titleMedium,
                    color = PulseColors.TextPrimary
                )
                TactileButton(
                    text = "Done",
                    onClick = onDismiss,
                    height = 32.dp
                )
            }
            HairlineHorizontalDivider()

            // Profile Picture, Name & Age Card
            LiquidGlassCard(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(PulseColors.IceCyan.copy(alpha = 0.22f))
                            .border(1.5.dp, PulseColors.IceCyan, CircleShape)
                            .clickable { photoPickerLauncher.launch("image/*") },
                        contentAlignment = Alignment.Center
                    ) {
                        if (profileBitmap != null) {
                            Image(
                                bitmap = profileBitmap.asImageBitmap(),
                                contentDescription = "Profile Picture",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Text(
                                text = userProfile.name.ifBlank { "D" }.take(2).uppercase(),
                                style = PulseTypography.titleMedium,
                                color = Color.White
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = userProfile.name.ifBlank { "Dock User" },
                            style = PulseTypography.titleMedium,
                            color = Color.White
                        )
                        Text(
                            text = if (userProfile.age.isNotBlank()) "Age ${userProfile.age} · Locked" else "Profile Ready",
                            style = PulseTelemetryType.MetaStrip,
                            color = PulseColors.TextSecondary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        TactileButton(
                            text = if (profileBitmap != null) "Change Photo" else "Add Profile Photo",
                            onClick = { photoPickerLauncher.launch("image/*") },
                            height = 30.dp
                        )
                    }
                }
            }

            // Own Pairing Code + Scannable Offline QR (Tap to Enlarge)
            LiquidGlassCard(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    DeterministicOfflineQr(
                        seed = qrPayload,
                        modifier = Modifier
                            .size(88.dp)
                            .clickable { showEnlargedQr = true }
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "YOUR PAIRING QR (TAP TO ZOOM)",
                            style = PulseTelemetryType.SpecLabel,
                            color = PulseColors.TextSecondary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Show this to a friend or scan theirs",
                            style = PulseTypography.bodyMedium,
                            color = PulseColors.TextPrimary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        TactileButton(
                            text = "Scan Friend's QR",
                            onClick = {
                                if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                                    launchQrScanner()
                                } else {
                                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                }
                            },
                            height = 36.dp,
                            backgroundColor = PulseColors.IceCyan,
                            contentColor = Color.White
                        )
                    }
                }
            }

            // Friend Requests
            LiquidGlassCard(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Friend Requests",
                            style = PulseTelemetryType.TopBarTitle,
                            color = PulseColors.TextPrimary
                        )
                        Text(
                            text = "Approval Required",
                            style = PulseTelemetryType.Badge,
                            color = PulseColors.TextSecondary
                        )
                    }
                    HairlineHorizontalDivider()

                    if (friendRequests.isEmpty()) {
                        Text(
                            text = "No new friend requests",
                            style = PulseTelemetryType.MetaStrip,
                            color = PulseColors.TextMuted
                        )
                    } else {
                        friendRequests.forEach { req ->
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        StatusDot(color = PulseColors.SignalGreen, size = 6.dp, pulsing = true)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = req.fullName,
                                            style = PulseTypography.titleSmall,
                                            color = PulseColors.TextPrimary
                                        )
                                    }
                                    Text(
                                        text = "${req.distanceMeters}m away",
                                        style = PulseTelemetryType.MetaStrip,
                                        color = PulseColors.IceCyan
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    TactileButton(
                                        text = "Accept",
                                        onClick = { onAcceptRequest(req.id) },
                                        modifier = Modifier.weight(1f),
                                        height = 36.dp,
                                        backgroundColor = PulseColors.IceCyan,
                                        contentColor = PulseColors.ObsidianBg,
                                        borderColor = PulseColors.TextPrimary
                                    )
                                    TactileButton(
                                        text = "Decline",
                                        onClick = { onRejectRequest(req.id) },
                                        modifier = Modifier.weight(1f),
                                        height = 36.dp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Walkie-Talkie Auto-Play Setting
            LiquidGlassCard(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Walkie-Talkie Speaker",
                        style = PulseTelemetryType.TopBarTitle,
                        color = PulseColors.TextPrimary
                    )
                    Text(
                        text = "Choose if trusted friends can talk directly on your speaker.",
                        style = PulseTelemetryType.MetaStrip,
                        color = PulseColors.TextSecondary
                    )
                    SegmentedSwitch(
                        options = DropInConsentMode.entries,
                        selected = dropInMode,
                        onSelect = onChangeDropInMode,
                        labelFor = { it.label },
                        accentForSelected = { mode ->
                            if (mode == DropInConsentMode.ALLOW) PulseColors.SignalRed else PulseColors.SignalGreen
                        }
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    if (showEnlargedQr) {
        Dialog(onDismissRequest = { showEnlargedQr = false }) {
            LiquidGlassCard(
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = userProfile.name.ifBlank { "Dock User" },
                        style = PulseTypography.titleLarge,
                        color = Color.White
                    )
                    Text(
                        text = userProfile.publicId,
                        style = PulseTelemetryType.MetaStrip,
                        color = PulseColors.IceCyan
                    )
                    DeterministicOfflineQr(
                        seed = qrPayload,
                        modifier = Modifier.size(230.dp)
                    )
                    TactileButton(
                        text = "Close",
                        onClick = { showEnlargedQr = false },
                        height = 42.dp,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun DeterministicOfflineQr(
    seed: String,
    modifier: Modifier = Modifier
) {
    val qrBitmap = remember(seed) {
        runCatching {
            val matrix = QRCodeWriter().encode(seed, BarcodeFormat.QR_CODE, 512, 512)
            val bmp = Bitmap.createBitmap(matrix.width, matrix.height, Bitmap.Config.RGB_565)
            for (x in 0 until matrix.width) {
                for (y in 0 until matrix.height) {
                    bmp.setPixel(
                        x,
                        y,
                        if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE
                    )
                }
            }
            bmp
        }.getOrNull()
    }
    Box(
        modifier = modifier
            .background(Color.White, RoundedCornerShape(14.dp))
            .padding(8.dp),
        contentAlignment = Alignment.Center
    ) {
        if (qrBitmap != null) {
            Image(
                bitmap = qrBitmap.asImageBitmap(),
                contentDescription = "Pairing QR",
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
