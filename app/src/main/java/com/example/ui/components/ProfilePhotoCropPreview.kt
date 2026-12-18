package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R

internal const val PROFILE_CROP_MIN_ZOOM = 1f
internal const val PROFILE_CROP_MAX_ZOOM = 2.5f

/**
 * Renders a circularly clipped image framed identically to the circular crop preview viewport,
 * with an optional loading overlay while the camera image is being cropped/processed.
 */
@Composable
fun FramedCircularAvatar(
    imageModel: Any?,
    imageWidth: Int,
    imageHeight: Int,
    zoom: Float,
    panX: Float,
    panY: Float,
    size: Dp,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    isLoading: Boolean = false
) {
    val safeW = imageWidth.coerceAtLeast(1)
    val safeH = imageHeight.coerceAtLeast(1)
    val safeZoom = zoom.coerceIn(PROFILE_CROP_MIN_ZOOM, PROFILE_CROP_MAX_ZOOM)

    val (baseWidthDp, baseHeightDp) = if (safeW >= safeH) {
        (size * (safeW.toFloat() / safeH.toFloat())) to size
    } else {
        size to (size * (safeH.toFloat() / safeW.toFloat()))
    }

    val density = LocalDensity.current
    val viewportPx = with(density) { size.toPx() }
    val baseWidthPx = with(density) { baseWidthDp.toPx() }
    val baseHeightPx = with(density) { baseHeightDp.toPx() }
    val maxPanXPx = ((baseWidthPx * safeZoom) - viewportPx).coerceAtLeast(0f) / 2f
    val maxPanYPx = ((baseHeightPx * safeZoom) - viewportPx).coerceAtLeast(0f) / 2f

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        if (imageModel != null) {
            AsyncImage(
                model = imageModel,
                contentDescription = contentDescription,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier
                    .requiredSize(width = baseWidthDp, height = baseHeightDp)
                    .graphicsLayer {
                        scaleX = safeZoom
                        scaleY = safeZoom
                        translationX = panX.coerceIn(-1f, 1f) * maxPanXPx
                        translationY = panY.coerceIn(-1f, 1f) * maxPanYPx
                    }
            )
        }
        if (isLoading || imageModel == null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = if (imageModel != null) 0.45f else 0.15f))
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size((size * 0.44f).coerceIn(14.dp, 24.dp)),
                    strokeWidth = 2.dp,
                    color = if (imageModel != null) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                )
            }
        }
    }
}

/**
 * Dedicated interactive Circular Crop Preview card shown immediately after camera capture
 * so the user sees a loading indicator while the image is being processed/cropped and can
 * inspect and frame their circular avatar before tapping Save Changes.
 */
@Composable
fun CircularCropPreviewCard(
    previewUri: String?,
    imageWidth: Int,
    imageHeight: Int,
    zoom: Float,
    panX: Float,
    panY: Float,
    enabled: Boolean,
    isProcessing: Boolean = false,
    onTransformChange: (newZoom: Float, newPanX: Float, newPanY: Float) -> Unit,
    onResetFrame: () -> Unit,
    onRetakeClick: () -> Unit,
    onChooseGalleryClick: (() -> Unit)? = null,
    onDiscardClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val safeW = imageWidth.coerceAtLeast(1)
    val safeH = imageHeight.coerceAtLeast(1)
    val safeZoom = zoom.coerceIn(PROFILE_CROP_MIN_ZOOM, PROFILE_CROP_MAX_ZOOM)
    val isAdjusted = safeZoom > 1.01f || kotlin.math.abs(panX) > 0.01f || kotlin.math.abs(panY) > 0.01f
    val ringColor = MaterialTheme.colorScheme.primary
    val previewCd = stringResource(R.string.profile_settings_crop_cd_preview)
    val loadingCd = stringResource(R.string.profile_settings_crop_cd_loading)

    var isImageDecoding by remember(previewUri) { mutableStateOf(!previewUri.isNullOrBlank()) }
    LaunchedEffect(previewUri) {
        if (previewUri.isNullOrBlank()) {
            isImageDecoding = false
        }
    }

    val showLoadingOverlay = isProcessing || previewUri.isNullOrBlank() || isImageDecoding
    val canInteract = enabled && !showLoadingOverlay

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.25.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("profile_settings_circular_crop_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Card Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Crop,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.profile_settings_crop_preview_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (showLoadingOverlay) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        if (showLoadingOverlay) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(12.dp),
                                strokeWidth = 1.75.dp,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        Text(
                            text = stringResource(
                                if (showLoadingOverlay) {
                                    R.string.profile_settings_crop_processing_badge
                                } else {
                                    R.string.profile_settings_crop_preview_badge
                                }
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (showLoadingOverlay) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            }
                        )
                    }
                }
            }

            Text(
                text = stringResource(R.string.profile_settings_crop_preview_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Interactive Circular Aperture Viewport
            BoxWithConstraints(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                val viewportSize = minOf(maxWidth, 232.dp)
                val (baseWidthDp, baseHeightDp) = if (safeW >= safeH) {
                    (viewportSize * (safeW.toFloat() / safeH.toFloat())) to viewportSize
                } else {
                    viewportSize to (viewportSize * (safeH.toFloat() / safeW.toFloat()))
                }

                val density = LocalDensity.current
                val viewportPx = with(density) { viewportSize.toPx() }
                val baseWidthPx = with(density) { baseWidthDp.toPx() }
                val baseHeightPx = with(density) { baseHeightDp.toPx() }
                val maxPanXPx = ((baseWidthPx * safeZoom) - viewportPx).coerceAtLeast(0f) / 2f
                val maxPanYPx = ((baseHeightPx * safeZoom) - viewportPx).coerceAtLeast(0f) / 2f

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(viewportSize)
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.scrim)
                        .semantics {
                            contentDescription = if (showLoadingOverlay) loadingCd else previewCd
                        }
                        .pointerInput(canInteract, safeW, safeH, viewportPx, safeZoom, panX, panY) {
                            if (!canInteract) return@pointerInput
                            detectTransformGestures { _, pan, gestureZoom, _ ->
                                val nextZoom = (safeZoom * gestureZoom)
                                    .coerceIn(PROFILE_CROP_MIN_ZOOM, PROFILE_CROP_MAX_ZOOM)
                                val nextMaxPanX = ((baseWidthPx * nextZoom) - viewportPx)
                                    .coerceAtLeast(0f) / 2f
                                val nextMaxPanY = ((baseHeightPx * nextZoom) - viewportPx)
                                    .coerceAtLeast(0f) / 2f

                                val currentTx = panX * maxPanXPx
                                val currentTy = panY * maxPanYPx
                                val nextTx = (currentTx + pan.x).coerceIn(-nextMaxPanX, nextMaxPanX)
                                val nextTy = (currentTy + pan.y).coerceIn(-nextMaxPanY, nextMaxPanY)

                                val nextPanX = if (nextMaxPanX > 0.5f) {
                                    (nextTx / nextMaxPanX).coerceIn(-1f, 1f)
                                } else {
                                    0f
                                }
                                val nextPanY = if (nextMaxPanY > 0.5f) {
                                    (nextTy / nextMaxPanY).coerceIn(-1f, 1f)
                                } else {
                                    0f
                                }
                                onTransformChange(nextZoom, nextPanX, nextPanY)
                            }
                        }
                        .testTag("profile_settings_circular_crop_viewport")
                ) {
                    if (!previewUri.isNullOrBlank()) {
                        AsyncImage(
                            model = previewUri,
                            contentDescription = null,
                            contentScale = ContentScale.FillBounds,
                            onLoading = { isImageDecoding = true },
                            onSuccess = { isImageDecoding = false },
                            onError = { isImageDecoding = false },
                            modifier = Modifier
                                .requiredSize(width = baseWidthDp, height = baseHeightDp)
                                .graphicsLayer {
                                    scaleX = safeZoom
                                    scaleY = safeZoom
                                    translationX = panX.coerceIn(-1f, 1f) * maxPanXPx
                                    translationY = panY.coerceIn(-1f, 1f) * maxPanYPx
                                }
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f))
                        )
                    }

                    // Circular cutout scrim + crisp ring + subtle framing guides
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                compositingStrategy = CompositingStrategy.Offscreen
                            }
                    ) {
                        val radius = (minOf(size.width, size.height) / 2f) - 4.dp.toPx()
                        val center = Offset(size.width / 2f, size.height / 2f)

                        // Dim area outside the circle
                        drawRect(color = Color.Black.copy(alpha = 0.58f))
                        drawCircle(
                            color = Color.Transparent,
                            radius = radius,
                            center = center,
                            blendMode = BlendMode.Clear
                        )

                        // Subtle framing crosshair guides inside the circle
                        val guideColor = Color.White.copy(alpha = 0.24f)
                        val guideStroke = 1.dp.toPx()
                        drawLine(
                            color = guideColor,
                            start = Offset(center.x - radius * 0.85f, center.y),
                            end = Offset(center.x + radius * 0.85f, center.y),
                            strokeWidth = guideStroke
                        )
                        drawLine(
                            color = guideColor,
                            start = Offset(center.x, center.y - radius * 0.85f),
                            end = Offset(center.x, center.y + radius * 0.85f),
                            strokeWidth = guideStroke
                        )

                        // Outer accent glow + crisp inner white crop border
                        drawCircle(
                            color = ringColor.copy(alpha = 0.9f),
                            radius = radius + 1.5.dp.toPx(),
                            center = center,
                            style = Stroke(width = 2.dp.toPx())
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = 0.95f),
                            radius = radius,
                            center = center,
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }

                    // Processing / Cropping Loading Overlay inside the circular preview viewport
                    androidx.compose.animation.AnimatedVisibility(
                        visible = showLoadingOverlay,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.55f))
                                .testTag("profile_settings_circular_crop_loading_indicator")
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                                tonalElevation = 4.dp,
                                border = BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                                )
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(28.dp),
                                        strokeWidth = 3.dp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = stringResource(R.string.profile_settings_crop_processing_label),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Zoom Slider & Re-center Control
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.ZoomIn,
                    contentDescription = stringResource(R.string.profile_settings_crop_zoom_label),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Slider(
                    value = safeZoom,
                    onValueChange = { nextZoom ->
                        onTransformChange(
                            nextZoom.coerceIn(PROFILE_CROP_MIN_ZOOM, PROFILE_CROP_MAX_ZOOM),
                            panX,
                            panY
                        )
                    },
                    enabled = canInteract,
                    valueRange = PROFILE_CROP_MIN_ZOOM..PROFILE_CROP_MAX_ZOOM,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("profile_settings_crop_zoom_slider")
                )
                if (isAdjusted) {
                    TextButton(
                        onClick = onResetFrame,
                        enabled = canInteract,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("profile_settings_crop_center_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CenterFocusStrong,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.profile_settings_crop_reset_frame))
                    }
                }
            }

            // Live Avatar Size Strip (Profile Card + Top Bar sizes)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.profile_settings_crop_live_sizes_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
                            modifier = Modifier.size(52.dp)
                        ) {
                            FramedCircularAvatar(
                                imageModel = previewUri,
                                imageWidth = safeW,
                                imageHeight = safeH,
                                zoom = safeZoom,
                                panX = panX,
                                panY = panY,
                                size = 52.dp,
                                contentDescription = stringResource(R.string.profile_settings_cd_avatar),
                                isLoading = showLoadingOverlay
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                            modifier = Modifier.size(36.dp)
                        ) {
                            FramedCircularAvatar(
                                imageModel = previewUri,
                                imageWidth = safeW,
                                imageHeight = safeH,
                                zoom = safeZoom,
                                panX = panX,
                                panY = panY,
                                size = 36.dp,
                                contentDescription = null,
                                isLoading = showLoadingOverlay
                            )
                        }
                    }
                }
            }

            // Retake, Gallery & Discard Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onRetakeClick,
                    enabled = canInteract,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("profile_settings_crop_retake_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.CameraAlt,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.profile_settings_retake_photo),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (onChooseGalleryClick != null) {
                    OutlinedButton(
                        onClick = onChooseGalleryClick,
                        enabled = canInteract,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("profile_settings_crop_gallery_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PhotoLibrary,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.profile_settings_choose_gallery),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                OutlinedButton(
                    onClick = onDiscardClick,
                    enabled = canInteract,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("profile_settings_crop_discard_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.profile_settings_crop_discard_photo),
                        modifier = Modifier.size(18.dp)
                    )
                    if (onChooseGalleryClick == null) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.profile_settings_crop_discard_photo),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
