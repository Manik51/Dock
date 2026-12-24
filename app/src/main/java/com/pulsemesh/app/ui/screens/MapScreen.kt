package com.pulsemesh.app.ui.screens

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.drawable.BitmapDrawable
import android.preference.PreferenceManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.pulsemesh.app.location.GpsFix
import com.pulsemesh.app.model.MeshPeer
import com.pulsemesh.app.service.BlipForegroundService
import com.pulsemesh.app.ui.components.LiquidGlassCard
import com.pulsemesh.app.ui.components.PulseIcons
import com.pulsemesh.app.ui.components.StatusDot
import com.pulsemesh.app.ui.theme.PulseColors
import com.pulsemesh.app.ui.theme.PulseMotion
import com.pulsemesh.app.ui.theme.PulseTelemetryType
import com.pulsemesh.app.ui.theme.PulseTypography
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.util.MapTileIndex
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import kotlin.math.roundToInt

private enum class MicPillState {
    IDLE,
    RECORDING,
    SENT
}

private fun createAppleDarkMapFilter(): android.graphics.ColorMatrixColorFilter {
    // Desaturate + invert + subtle cool navy tint for an Apple Maps Dark Mode look
    val desaturate = android.graphics.ColorMatrix().apply { setSaturation(0.22f) }
    val invertAndTint = android.graphics.ColorMatrix(
        floatArrayOf(
            -0.88f, 0f, 0f, 0f, 232f,
            0f, -0.86f, 0f, 0f, 236f,
            0f, 0f, -0.80f, 0f, 245f,
            0f, 0f, 0f, 1f, 0f
        )
    )
    desaturate.postConcat(invertAndTint)
    return android.graphics.ColorMatrixColorFilter(desaturate)
}

@Composable
fun MapScreen(
    peers: List<MeshPeer>,
    selectedPeerId: String?,
    gpsFix: GpsFix,
    onSelectPeer: (MeshPeer) -> Unit,
    onCallPeer: (MeshPeer) -> Unit,
    onMessagePeer: (MeshPeer) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenMenu: () -> Unit = {},
    onOpenNameDrop: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var isRadarEnabled by remember { mutableStateOf(true) }
    var centeredOnRealFix by remember { mutableStateOf(false) }
    var micState by remember { mutableStateOf(MicPillState.IDLE) }
    var micSec by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()

    val infiniteRadar = rememberInfiniteTransition(label = "mapRadar")
    val radarAngle by infiniteRadar.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(3200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "radarAngle"
    )

    val micWidth by animateDpAsState(
        targetValue = if (micState == MicPillState.IDLE) 66.dp else 248.dp,
        animationSpec = PulseMotion.mechanicalSpring(),
        label = "micPillWidth"
    )

    LaunchedEffect(micState) {
        if (micState == MicPillState.RECORDING) {
            micSec = 1
            while (micState == MicPillState.RECORDING) {
                delay(1000)
                micSec += 1
            }
        }
    }

    // Configure osmdroid once with persistent 250MB offline tile cache & dark loading canvas
    val mapView = remember {
        val cfg = Configuration.getInstance()
        cfg.load(context, PreferenceManager.getDefaultSharedPreferences(context))
        val cacheBase = java.io.File(context.cacheDir, "osmdroid")
        cacheBase.mkdirs()
        cfg.osmdroidBasePath = cacheBase
        cfg.osmdroidTileCache = java.io.File(cacheBase, "tiles")
        cfg.tileDownloadThreads = 4
        cfg.tileFileSystemCacheMaxBytes = 250L * 1024 * 1024
        cfg.userAgentValue = "DockMeshApp/1.0 (Android; OfflineMesh)"

        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            overlayManager.tilesOverlay.setColorFilter(createAppleDarkMapFilter())
            setMultiTouchControls(true)
            isTilesScaledToDpi = true
            setUseDataConnection(true)
            isHorizontalMapRepetitionEnabled = true
            isVerticalMapRepetitionEnabled = false
            setScrollableAreaLimitLatitude(
                MapView.getTileSystem().maxLatitude,
                MapView.getTileSystem().minLatitude,
                0
            )
            minZoomLevel = 13.5
            maxZoomLevel = 19.0
            overlayManager.tilesOverlay.loadingBackgroundColor = android.graphics.Color.parseColor("#0A0C12")
            overlayManager.tilesOverlay.loadingLineColor = android.graphics.Color.parseColor("#1E293B")
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            controller.setZoom(15.5)
            if (gpsFix.hasRealFix) {
                controller.setCenter(GeoPoint(gpsFix.latitude, gpsFix.longitude))
            } else {
                controller.setCenter(GeoPoint(22.5726, 88.3639))
            }
        }
    }

    val youDotDrawable = remember {
        val sizePx = 54
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bmp)
        val cx = sizePx / 2f
        val cy = sizePx / 2f
        val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(85, 10, 132, 255)
        }
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
        }
        val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.rgb(10, 132, 255)
        }
        canvas.drawCircle(cx, cy, 24f, haloPaint)
        canvas.drawCircle(cx, cy, 13f, ringPaint)
        canvas.drawCircle(cx, cy, 9.5f, corePaint)
        BitmapDrawable(context.resources, bmp)
    }

    DisposableEffect(Unit) {
        mapView.onResume()
        onDispose { mapView.onPause() }
    }

    LaunchedEffect(gpsFix.latitude, gpsFix.longitude, gpsFix.hasRealFix, peers) {
        mapView.overlays.clear()
        if (gpsFix.hasRealFix) {
            val myPoint = GeoPoint(gpsFix.latitude, gpsFix.longitude)
            if (!centeredOnRealFix) {
                centeredOnRealFix = true
                mapView.controller.animateTo(myPoint)
                mapView.controller.setZoom(16.2)
            }

            // Lock map panning to a strict 3 km radius around user's exact location
            val latDelta = 3.0 / 111.32
            val lonDelta = 3.0 / (111.32 * kotlin.math.cos(Math.toRadians(gpsFix.latitude)).coerceAtLeast(0.2))
            mapView.setScrollableAreaLimitDouble(
                org.osmdroid.util.BoundingBox(
                    gpsFix.latitude + latDelta,
                    gpsFix.longitude + lonDelta,
                    gpsFix.latitude - latDelta,
                    gpsFix.longitude - lonDelta
                )
            )

            // 3 km Mesh Boundary Ring
            val rangeBoundary = org.osmdroid.views.overlay.Polygon(mapView).apply {
                points = org.osmdroid.views.overlay.Polygon.pointsAsCircle(myPoint, 3000.0)
                fillPaint.color = android.graphics.Color.TRANSPARENT
                outlinePaint.color = android.graphics.Color.argb(110, 56, 189, 248)
                outlinePaint.strokeWidth = 2.5f
            }
            mapView.overlays.add(rangeBoundary)

            // Live GPS Accuracy Circle on OpenStreetMap
            val accuracyCircle = org.osmdroid.views.overlay.Polygon(mapView).apply {
                points = org.osmdroid.views.overlay.Polygon.pointsAsCircle(
                    myPoint,
                    gpsFix.accuracyMeters.coerceIn(6f, 120f).toDouble()
                )
                fillPaint.color = android.graphics.Color.argb(42, 10, 132, 255)
                outlinePaint.color = android.graphics.Color.argb(160, 10, 132, 255)
                outlinePaint.strokeWidth = 2f
            }
            mapView.overlays.add(accuracyCircle)

            // Mesh Link Lines to Connected Friends with a real GPS position
            peers.forEach { peer ->
                if (!peer.hasPosition) return@forEach
                val linkLine = org.osmdroid.views.overlay.Polyline(mapView).apply {
                    setPoints(listOf(myPoint, GeoPoint(peer.latitude, peer.longitude)))
                    outlinePaint.color = android.graphics.Color.argb(190, 48, 209, 88)
                    outlinePaint.strokeWidth = 4.5f
                }
                mapView.overlays.add(linkLine)
            }

            // User Live GPS Marker
            val youMarker = Marker(mapView).apply {
                position = myPoint
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                icon = youDotDrawable
                title = "You (${gpsFix.formattedCoords()})"
            }
            mapView.overlays.add(youMarker)
        }

        // Connected Nearby Friends Markers (only with a real GPS position)
        peers.forEach { peer ->
            if (!peer.hasPosition) return@forEach
            val m = Marker(mapView).apply {
                position = GeoPoint(peer.latitude, peer.longitude)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                title = "${peer.fullName} · ${peer.distanceMeters.roundToInt()}m"
                setOnMarkerClickListener { _, _ ->
                    onSelectPeer(peer)
                    true
                }
            }
            mapView.overlays.add(m)
        }
        mapView.invalidate()
    }

    val selectedPeer = peers.firstOrNull { it.id == selectedPeerId } ?: peers.firstOrNull()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(PulseColors.ObsidianBg)
    ) {
        // Real Interactive OpenStreetMap / Satellite MapView (Pinch-to-Zoom, Pan, Slide)
        AndroidView(
            factory = { mapView },
            modifier = Modifier.fillMaxSize()
        )

        // Optional Live Radar Sweep Overlay over Map (controlled by RADAR ON/OFF switch)
        if (isRadarEnabled) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width * 0.5f, size.height * 0.5f)
                val maxR = size.minDimension * 0.42f
                listOf(0.35f, 0.68f, 1.0f).forEach { frac ->
                    drawCircle(
                        color = PulseColors.IceCyan.copy(alpha = 0.24f),
                        radius = maxR * frac,
                        center = center,
                        style = Stroke(width = 1.2.dp.toPx())
                    )
                }
                rotate(degrees = radarAngle, pivot = center) {
                    drawArc(
                        brush = Brush.sweepGradient(
                            0.0f to Color.Transparent,
                            0.75f to Color.Transparent,
                            0.94f to PulseColors.IceCyan.copy(alpha = 0.16f),
                            1.0f to PulseColors.SignalGreen.copy(alpha = 0.34f),
                            center = center
                        ),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = true,
                        topLeft = Offset(center.x - maxR, center.y - maxR),
                        size = androidx.compose.ui.geometry.Size(maxR * 2f, maxR * 2f)
                    )
                }
            }
        }

        // Top Bar: Menu, Live Status, Satellite/Street Toggle, Pair, Key
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color(0xF2FFFFFF))
                        .clickable(onClick = onOpenMenu),
                    contentAlignment = Alignment.Center
                ) {
                    PulseIcons.MenuLinesIcon(tint = Color(0xFF090A0F), size = 16.dp)
                }

                LiquidGlassCard(shape = RoundedCornerShape(22.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        StatusDot(color = PulseColors.SignalGreen, size = 6.dp, pulsing = true)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (peers.isEmpty()) "Dock · Scanning" else "Dock · ${peers.size} Connected",
                            style = PulseTelemetryType.Badge,
                            color = Color.White
                        )
                    }
                }

                LiquidGlassCard(
                    shape = CircleShape,
                    modifier = Modifier
                        .size(40.dp)
                        .clickable(onClick = onOpenNameDrop)
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Pair", style = PulseTelemetryType.Badge, color = PulseColors.IceCyan)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Right-side RADAR ON/OFF + Zoom + / - / Recenter Controls
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.End,
                modifier = Modifier.align(Alignment.End)
            ) {
                LiquidGlassCard(
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.clickable { isRadarEnabled = !isRadarEnabled }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    ) {
                        StatusDot(
                            color = if (isRadarEnabled) PulseColors.SignalGreen else PulseColors.TextMuted,
                            size = 6.dp,
                            pulsing = isRadarEnabled
                        )
                        Text(
                            text = if (isRadarEnabled) "RADAR ON" else "RADAR OFF",
                            style = PulseTelemetryType.Badge,
                            color = if (isRadarEnabled) PulseColors.SignalGreen else PulseColors.TextSecondary
                        )
                    }
                }
                MapControlCircle(
                    onClick = {
                        if (mapView.zoomLevelDouble < mapView.maxZoomLevel - 0.25) {
                            mapView.controller.zoomIn()
                        }
                    },
                    content = { PulseIcons.PlusIcon(tint = Color.White, size = 15.dp) }
                )
                MapControlCircle(
                    onClick = { mapView.controller.zoomOut() },
                    content = { PulseIcons.MinusIcon(tint = Color.White, size = 15.dp) }
                )
                MapControlCircle(
                    onClick = {
                        mapView.controller.animateTo(GeoPoint(gpsFix.latitude, gpsFix.longitude))
                        mapView.controller.setZoom(16.5)
                    },
                    content = { PulseIcons.CrosshairIcon(tint = PulseColors.IceCyan, size = 15.dp) }
                )
            }
        }

        // Bottom Friend Card (Real Connected Peers Only) + Expanding Mic Pill
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            LiquidGlassCard(
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (selectedPeer == null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "GPS: ${gpsFix.formattedCoords()}",
                                style = PulseTypography.titleSmall,
                                color = Color.White
                            )
                            Text(
                                text = "No friends connected yet · Tap Pair or Friends tab",
                                style = PulseTelemetryType.Badge,
                                color = PulseColors.TextSecondary
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(PulseColors.IceCyan)
                                .clickable(onClick = onOpenSettings)
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                        ) {
                            Text("Settings", style = PulseTelemetryType.Badge, color = Color.White)
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = if (selectedPeer.hasPosition) {
                                    "${selectedPeer.fullName} · ${selectedPeer.distanceMeters.roundToInt()}m"
                                } else {
                                    selectedPeer.fullName
                                },
                                style = PulseTypography.titleSmall,
                                color = Color.White
                            )
                            Text(
                                text = if (selectedPeer.hasPosition) "Hold mic to speak live on speaker" else "Connected · waiting for friend's GPS",
                                style = PulseTelemetryType.Badge,
                                color = PulseColors.TextSecondary
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0x330A84FF))
                                    .border(1.dp, Color(0x550A84FF), RoundedCornerShape(12.dp))
                                    .clickable { onCallPeer(selectedPeer) }
                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                            ) {
                                Text("Call", style = PulseTelemetryType.Badge, color = Color.White)
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0x1EFFFFFF))
                                    .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(12.dp))
                                    .clickable { onMessagePeer(selectedPeer) }
                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                            ) {
                                Text("Chat", style = PulseTelemetryType.Badge, color = Color.White)
                            }
                        }
                    }
                }
            }

            // Expanding Mic Capsule (00 MIN. 🔴/🟢 02 SEC.)
            Box(
                modifier = Modifier
                    .width(micWidth)
                    .height(66.dp)
                    .clip(CircleShape)
                    .background(Color(0xF2111520))
                    .border(
                        1.2.dp,
                        when (micState) {
                            MicPillState.RECORDING -> PulseColors.SignalRed
                            MicPillState.SENT -> PulseColors.SignalGreen
                            MicPillState.IDLE -> Color(0x4DFFFFFF)
                        },
                        CircleShape
                    )
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onPress = {
                                micState = MicPillState.RECORDING
                                val audio = BlipForegroundService.audioEngine
                                val mesh = BlipForegroundService.meshManager
                                audio?.startTransmitting(scope) { b64 ->
                                    mesh?.broadcastPacket("VOICE", b64)
                                }
                                tryAwaitRelease()
                                audio?.stopTransmitting()
                                micState = MicPillState.SENT
                                scope.launch {
                                    delay(1300)
                                    if (micState == MicPillState.SENT) {
                                        micState = MicPillState.IDLE
                                    }
                                }
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                if (micState == MicPillState.IDLE) {
                    PulseIcons.MicIcon(tint = Color.White, size = 24.dp)
                } else {
                    val orbColor = if (micState == MicPillState.SENT) PulseColors.SignalGreen else PulseColors.SignalRed
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 22.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(horizontalAlignment = Alignment.Start) {
                            Text("00", style = PulseTypography.titleMedium, color = Color.White)
                            Text("MIN.", style = PulseTelemetryType.Badge, color = PulseColors.TextMuted)
                        }

                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        colors = listOf(orbColor, orbColor.copy(alpha = 0.25f), Color.Transparent)
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            StatusDot(color = orbColor, size = 14.dp)
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            AnimatedContent(
                                targetState = micSec,
                                transitionSpec = {
                                    (slideInVertically { it } + fadeIn())
                                        .togetherWith(slideOutVertically { -it } + fadeOut())
                                },
                                label = "secOdometer"
                            ) { sec ->
                                Text(
                                    text = sec.toString().padStart(2, '0'),
                                    style = PulseTypography.titleMedium,
                                    color = Color.White
                                )
                            }
                            Text("SEC.", style = PulseTelemetryType.Badge, color = PulseColors.TextMuted)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MapControlCircle(
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    LiquidGlassCard(
        shape = CircleShape,
        modifier = Modifier
            .size(38.dp)
            .clickable(onClick = onClick)
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            content()
        }
    }
}
