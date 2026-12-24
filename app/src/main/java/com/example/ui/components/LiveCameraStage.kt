package com.example.ui.components

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.Settings
import android.util.Base64
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.LiveCameraFrame
import com.example.data.LiveRoom
import com.example.data.LiveStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max

private const val LIVE_CAMERA_TAG = "LiveCameraStage"
private const val FRAME_MAX_DIMENSION = 280
private const val FRAME_MAX_BASE64_CHARS = 24000
private const val FRAME_INTERVAL_MS = 3000L

@Composable
fun HostLiveCameraStage(
    room: LiveRoom,
    hostPhotoData: String,
    hostAvatarKey: String,
    onCameraStateChanged: (enabled: Boolean, facing: String) -> Unit,
    onPublishFrame: (frameData: String, facing: String, active: Boolean) -> Unit,
    onClearFrame: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val status = LiveStatus.fromApi(room.status)

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionDeniedOnce by remember { mutableStateOf(false) }

    var cameraEnabled by remember(room.id) { mutableStateOf(room.cameraEnabled && status != LiveStatus.ENDED) }
    var useFrontCamera by remember(room.id) { mutableStateOf(room.cameraFacing != "BACK") }
    var hasMultipleCameras by remember { mutableStateOf(false) }
    var hasFlash by remember { mutableStateOf(false) }
    var flashEnabled by remember { mutableStateOf(false) }
    var sharePreviewEnabled by remember(room.id) { mutableStateOf(true) }
    var isExpanded by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var isStreaming by remember { mutableStateOf(false) }

    var activeCamera by remember { mutableStateOf<Camera?>(null) }
    var cameraProviderRef by remember { mutableStateOf<ProcessCameraProvider?>(null) }

    val previewView = remember(context) {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        permissionDeniedOnce = !granted
        if (granted) {
            cameraEnabled = true
            cameraError = null
            onCameraStateChanged(true, if (useFrontCamera) "FRONT" else "BACK")
        } else {
            cameraEnabled = false
            onCameraStateChanged(false, if (useFrontCamera) "FRONT" else "BACK")
        }
    }

    // Automatically request camera permission once if host started room with camera enabled.
    LaunchedEffect(room.id) {
        if (cameraEnabled && !hasCameraPermission && !permissionDeniedOnce) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    // Turn off camera automatically when live ends.
    LaunchedEffect(status) {
        if (status == LiveStatus.ENDED && cameraEnabled) {
            cameraEnabled = false
            flashEnabled = false
            onClearFrame()
        }
    }

    // Observe CameraX PreviewView stream state.
    DisposableEffect(previewView, lifecycleOwner) {
        val observer = androidx.lifecycle.Observer<PreviewView.StreamState> { state ->
            isStreaming = state == PreviewView.StreamState.STREAMING
        }
        previewView.previewStreamState.observe(lifecycleOwner, observer)
        onDispose {
            previewView.previewStreamState.removeObserver(observer)
        }
    }

    // Bind / unbind CameraX lifecycle.
    DisposableEffect(hasCameraPermission, cameraEnabled, useFrontCamera, status, lifecycleOwner) {
        if (!hasCameraPermission || !cameraEnabled || status == LiveStatus.ENDED) {
            try {
                cameraProviderRef?.unbindAll()
            } catch (_: Exception) {
            }
            activeCamera = null
            hasFlash = false
            flashEnabled = false
            isStreaming = false
            return@DisposableEffect onDispose {}
        }

        val executor = ContextCompat.getMainExecutor(context)
        val future = ProcessCameraProvider.getInstance(context)
        var disposed = false

        future.addListener(
            {
                if (disposed) return@addListener
                try {
                    val provider = future.get()
                    cameraProviderRef = provider

                    val hasFront = provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)
                    val hasBack = provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)
                    hasMultipleCameras = hasFront && hasBack

                    val selector = when {
                        useFrontCamera && hasFront -> CameraSelector.DEFAULT_FRONT_CAMERA
                        !useFrontCamera && hasBack -> CameraSelector.DEFAULT_BACK_CAMERA
                        hasFront -> CameraSelector.DEFAULT_FRONT_CAMERA
                        hasBack -> CameraSelector.DEFAULT_BACK_CAMERA
                        else -> null
                    }

                    if (selector == null) {
                        cameraError = "Aucune caméra détectée sur cet appareil."
                        return@addListener
                    }

                    cameraError = null
                    val preview = Preview.Builder().build().also {
                        it.setSurfaceProvider(previewView.surfaceProvider)
                    }

                    provider.unbindAll()
                    val cam = provider.bindToLifecycle(lifecycleOwner, selector, preview)
                    activeCamera = cam
                    hasFlash = cam.cameraInfo.hasFlashUnit() && selector == CameraSelector.DEFAULT_BACK_CAMERA
                    if (!hasFlash) {
                        flashEnabled = false
                    } else {
                        cam.cameraControl.enableTorch(flashEnabled)
                    }
                } catch (e: Exception) {
                    Log.w(LIVE_CAMERA_TAG, "Impossible d'ouvrir la caméra", e)
                    cameraError = "Caméra indisponible pour le moment."
                }
            },
            executor
        )

        onDispose {
            disposed = true
            try {
                cameraProviderRef?.unbindAll()
            } catch (_: Exception) {
            }
            activeCamera = null
            isStreaming = false
        }
    }

    // Apply flash / torch toggles.
    LaunchedEffect(flashEnabled, activeCamera, hasFlash) {
        try {
            if (hasFlash) {
                activeCamera?.cameraControl?.enableTorch(flashEnabled)
            }
        } catch (_: Exception) {
        }
    }

    // Periodically share low-bandwidth compressed camera snapshot with viewers.
    LaunchedEffect(
        room.id,
        hasCameraPermission,
        cameraEnabled,
        sharePreviewEnabled,
        status,
        useFrontCamera
    ) {
        if (!hasCameraPermission || !cameraEnabled || !sharePreviewEnabled || status != LiveStatus.LIVE) {
            return@LaunchedEffect
        }
        val facing = if (useFrontCamera) "FRONT" else "BACK"
        while (isActive) {
            if (isStreaming) {
                val rawBitmap = try {
                    previewView.bitmap
                } catch (_: Exception) {
                    null
                }
                if (rawBitmap != null) {
                    val encoded = withContext(Dispatchers.IO) {
                        encodeLiveFrameToBase64(rawBitmap)
                    }
                    rawBitmap.recycle()
                    if (encoded.isNotBlank()) {
                        onPublishFrame(encoded, facing, true)
                    }
                }
            }
            delay(FRAME_INTERVAL_MS)
        }
    }

    // Ensure remote preview clears when leaving the host stage.
    DisposableEffect(room.id) {
        onDispose {
            onClearFrame()
        }
    }

    val stageHeight by animateDpAsState(
        targetValue = if (isExpanded) 356.dp else 226.dp,
        label = "host_stage_height"
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        border = BorderStroke(
            width = 1.dp,
            color = if (cameraEnabled && status == LiveStatus.LIVE) {
                MaterialTheme.colorScheme.error.copy(alpha = 0.65f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .height(stageHeight)
            .clip(RoundedCornerShape(20.dp))
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (hasCameraPermission && cameraEnabled && status != LiveStatus.ENDED && cameraError == null) {
                AndroidView(
                    factory = { previewView },
                    modifier = Modifier.fillMaxSize()
                )
                if (!isStreaming) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.85f))
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Activation de la caméra…",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                // Fallback panel when camera is off, permission denied, or hardware unavailable.
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    MaterialTheme.colorScheme.surfaceContainerHigh,
                                    MaterialTheme.colorScheme.surfaceContainerHighest
                                )
                            )
                        )
                        .padding(16.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        UserAvatar(
                            displayName = room.hostName,
                            photoData = hostPhotoData,
                            avatarKey = hostAvatarKey,
                            size = 56.dp
                        )
                        Text(
                            text = when {
                                status == LiveStatus.ENDED -> "Live terminé • Caméra coupée"
                                cameraError != null -> cameraError!!
                                !hasCameraPermission && permissionDeniedOnce ->
                                    "Autorisez la caméra pour diffuser votre image en direct."
                                else -> "Caméra en pause (mode salon texte & Q&A)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        if (status != LiveStatus.ENDED && cameraError == null) {
                            if (!hasCameraPermission) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                                        modifier = Modifier.testTag("live_request_camera_permission_button")
                                    ) {
                                        Icon(Icons.Rounded.Videocam, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Autoriser")
                                    }
                                    if (permissionDeniedOnce) {
                                        FilledTonalButton(
                                            onClick = {
                                                val intent = Intent(
                                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                                    Uri.fromParts("package", context.packageName, null)
                                                )
                                                context.startActivity(intent)
                                            },
                                            modifier = Modifier.testTag("live_open_settings_button")
                                        ) {
                                            Text("Paramètres")
                                        }
                                    }
                                }
                            } else if (!cameraEnabled) {
                                FilledTonalButton(
                                    onClick = {
                                        cameraEnabled = true
                                        onCameraStateChanged(true, if (useFrontCamera) "FRONT" else "BACK")
                                    },
                                    modifier = Modifier.testTag("live_enable_camera_button")
                                ) {
                                    Icon(Icons.Rounded.Videocam, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Allumer la caméra")
                                }
                            }
                        }
                    }
                }
            }

            // Top overlay badges
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(10.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = if (status == LiveStatus.LIVE) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.78f)
                        },
                        shape = RoundedCornerShape(100.dp)
                    ) {
                        Text(
                            text = if (status == LiveStatus.LIVE) "● EN DIRECT" else status.labelFr.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (status == LiveStatus.LIVE) {
                                MaterialTheme.colorScheme.onError
                            } else {
                                MaterialTheme.colorScheme.inverseOnSurface
                            },
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    if (cameraEnabled && sharePreviewEnabled && status == LiveStatus.LIVE) {
                        Surface(
                            color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(100.dp)
                        ) {
                            Text(
                                text = "Flux partagé",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.inverseOnSurface,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(100.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.People,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.inverseOnSurface,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = room.viewersCount.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.inverseOnSurface
                        )
                    }
                }
            }

            // Bottom camera controls
            if (status != LiveStatus.ENDED) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(8.dp)
                ) {
                    FilledTonalIconButton(
                        onClick = {
                            if (!hasCameraPermission) {
                                permissionLauncher.launch(Manifest.permission.CAMERA)
                            } else {
                                val next = !cameraEnabled
                                cameraEnabled = next
                                if (!next) {
                                    flashEnabled = false
                                    onClearFrame()
                                }
                                onCameraStateChanged(next, if (useFrontCamera) "FRONT" else "BACK")
                            }
                        },
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = if (cameraEnabled) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f)
                            } else {
                                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.92f)
                            },
                            contentColor = if (cameraEnabled) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onErrorContainer
                            }
                        ),
                        modifier = Modifier.testTag("live_camera_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (cameraEnabled) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
                            contentDescription = stringResource(
                                if (cameraEnabled) R.string.cd_camera_toggle_off else R.string.cd_camera_toggle_on
                            )
                        )
                    }

                    if (cameraEnabled && hasCameraPermission && hasMultipleCameras) {
                        FilledTonalIconButton(
                            onClick = {
                                val nextFront = !useFrontCamera
                                useFrontCamera = nextFront
                                if (nextFront) flashEnabled = false
                                onCameraStateChanged(true, if (nextFront) "FRONT" else "BACK")
                            },
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.78f),
                                contentColor = MaterialTheme.colorScheme.inverseOnSurface
                            ),
                            modifier = Modifier.testTag("live_camera_switch_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Cameraswitch,
                                contentDescription = stringResource(R.string.cd_camera_switch)
                            )
                        }
                    }

                    if (cameraEnabled && hasCameraPermission && hasFlash) {
                        FilledTonalIconButton(
                            onClick = { flashEnabled = !flashEnabled },
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = if (flashEnabled) {
                                    MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.92f)
                                } else {
                                    MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.78f)
                                },
                                contentColor = if (flashEnabled) {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.inverseOnSurface
                                }
                            ),
                            modifier = Modifier.testTag("live_camera_flash_button")
                        ) {
                            Icon(
                                imageVector = if (flashEnabled) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                                contentDescription = stringResource(
                                    if (flashEnabled) R.string.cd_camera_flash_off else R.string.cd_camera_flash_on
                                )
                            )
                        }
                    }

                    if (cameraEnabled && hasCameraPermission && status == LiveStatus.LIVE) {
                        Surface(
                            onClick = {
                                val next = !sharePreviewEnabled
                                sharePreviewEnabled = next
                                if (!next) onClearFrame()
                            },
                            shape = CircleShape,
                            color = if (sharePreviewEnabled) {
                                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.92f)
                            } else {
                                MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.78f)
                            },
                            modifier = Modifier.testTag("live_share_preview_toggle")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .height(48.dp)
                                    .padding(horizontal = 12.dp)
                            ) {
                                Text(
                                    text = if (sharePreviewEnabled) "Aperçu ON" else "Local",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (sharePreviewEnabled) {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.inverseOnSurface
                                    }
                                )
                            }
                        }
                    }

                    FilledTonalIconButton(
                        onClick = { isExpanded = !isExpanded },
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.78f),
                            contentColor = MaterialTheme.colorScheme.inverseOnSurface
                        ),
                        modifier = Modifier.testTag("live_camera_expand_button")
                    ) {
                        Icon(
                            imageVector = if (isExpanded) Icons.Rounded.CloseFullscreen else Icons.Rounded.OpenInFull,
                            contentDescription = stringResource(
                                if (isExpanded) R.string.cd_camera_collapse else R.string.cd_camera_expand
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ViewerLiveCameraStage(
    room: LiveRoom,
    hostPhotoData: String,
    hostAvatarKey: String,
    liveFrame: LiveCameraFrame?,
    modifier: Modifier = Modifier
) {
    val status = LiveStatus.fromApi(room.status)
    var isExpanded by remember { mutableStateOf(false) }

    val decodedFrame = remember(liveFrame?.frameData, liveFrame?.active) {
        if (liveFrame?.active == true && liveFrame.frameData.isNotBlank()) {
            decodeLiveFrameBitmap(liveFrame.frameData)
        } else {
            null
        }
    }

    val stageHeight by animateDpAsState(
        targetValue = if (isExpanded) 340.dp else 210.dp,
        label = "viewer_stage_height"
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .height(stageHeight)
            .clip(RoundedCornerShape(20.dp))
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (room.cameraEnabled && status == LiveStatus.LIVE && decodedFrame != null) {
                Image(
                    bitmap = decodedFrame,
                    contentDescription = stringResource(R.string.cd_live_camera_feed),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    MaterialTheme.colorScheme.surfaceContainerHigh,
                                    MaterialTheme.colorScheme.surfaceContainerHighest
                                )
                            )
                        )
                        .padding(16.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        UserAvatar(
                            displayName = room.hostName,
                            photoData = hostPhotoData,
                            avatarKey = hostAvatarKey,
                            size = 56.dp
                        )
                        Text(
                            text = when {
                                status == LiveStatus.ENDED -> "Ce Live est terminé"
                                room.cameraEnabled && status == LiveStatus.LIVE ->
                                    "En attente de l'aperçu caméra de ${room.hostName}…"
                                else -> "${room.hostName} • Salon interactif (caméra éteinte)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // Bottom subtle readability gradient
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Transparent,
                                MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.55f)
                            )
                        )
                    )
            )

            // Top overlay badges
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(10.dp)
            ) {
                Surface(
                    color = if (status == LiveStatus.LIVE) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.78f)
                    },
                    shape = RoundedCornerShape(100.dp)
                ) {
                    Text(
                        text = if (status == LiveStatus.LIVE) "● EN DIRECT" else status.labelFr.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (status == LiveStatus.LIVE) {
                            MaterialTheme.colorScheme.onError
                        } else {
                            MaterialTheme.colorScheme.inverseOnSurface
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                Surface(
                    color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(100.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.People,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.inverseOnSurface,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = room.viewersCount.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.inverseOnSurface
                        )
                    }
                }
            }

            // Bottom label + expand button
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = room.hostName,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (decodedFrame != null) {
                            MaterialTheme.colorScheme.inverseOnSurface
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                    if (decodedFrame != null && room.cameraEnabled && status == LiveStatus.LIVE) {
                        Text(
                            text = "Aperçu caméra en direct",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.85f)
                        )
                    }
                }

                FilledTonalIconButton(
                    onClick = { isExpanded = !isExpanded },
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.72f),
                        contentColor = MaterialTheme.colorScheme.inverseOnSurface
                    ),
                    modifier = Modifier.testTag("live_viewer_expand_button")
                ) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Rounded.CloseFullscreen else Icons.Rounded.OpenInFull,
                        contentDescription = stringResource(
                            if (isExpanded) R.string.cd_camera_collapse else R.string.cd_camera_expand
                        )
                    )
                }
            }
        }
    }
}

private fun encodeLiveFrameToBase64(source: Bitmap): String {
    return try {
        val maxEdge = max(source.width, source.height).coerceAtLeast(1)
        val scale = if (maxEdge > FRAME_MAX_DIMENSION) {
            FRAME_MAX_DIMENSION.toFloat() / maxEdge.toFloat()
        } else {
            1f
        }
        val targetW = (source.width * scale).toInt().coerceAtLeast(1)
        val targetH = (source.height * scale).toInt().coerceAtLeast(1)
        val scaled = if (scale < 1f) {
            Bitmap.createScaledBitmap(source, targetW, targetH, true)
        } else {
            source
        }

        val out = ByteArrayOutputStream()
        var quality = 46
        var encoded = ""
        while (quality >= 24) {
            out.reset()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
            val candidate = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            if (candidate.length <= FRAME_MAX_BASE64_CHARS) {
                encoded = candidate
                break
            }
            quality -= 8
        }

        if (scaled !== source) {
            scaled.recycle()
        }
        encoded
    } catch (e: Exception) {
        Log.w(LIVE_CAMERA_TAG, "Frame encoding failed", e)
        ""
    }
}

private fun decodeLiveFrameBitmap(base64: String): ImageBitmap? {
    return try {
        val bytes = Base64.decode(base64, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    } catch (_: Exception) {
        null
    }
}
