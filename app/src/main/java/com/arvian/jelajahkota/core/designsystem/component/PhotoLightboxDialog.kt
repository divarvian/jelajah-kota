package com.arvian.jelajahkota.core.designsystem.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import coil3.compose.SubcomposeAsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.arvian.jelajahkota.core.designsystem.theme.ErrorRedDark
import com.arvian.jelajahkota.core.designsystem.theme.Lato
import com.arvian.jelajahkota.core.designsystem.theme.White

data class LightboxPhotoItem(
    val id: String,
    val imageUrl: String? = null,
    @param:DrawableRes val fallbackResId: Int = 0,
    val uploaderName: String? = null,
    val uploaderAvatarUrl: String? = null,
    val dateLabel: String? = null,
    val caption: String? = null,
    val placeId: String? = null,
    val placeName: String? = null,
    val isOwnedByCurrentUser: Boolean = false
)

/**
 * Fullscreen swipeable + pinch/double-tap zoomable photo viewer shared between
 * PlaceDetail (official catalog photos) and PlaceGallery (visitor photos).
 * - Preserves horizontal swipe for HorizontalPager when scale == 1x.
 * - Forces light-on-dark status bar icons even in Light theme.
 * - Adds statusBarsPadding + navigationBarsPadding and truthful broken-image UI.
 */
@Composable
fun PhotoLightboxDialog(
    items: List<LightboxPhotoItem>,
    initialIndex: Int,
    onDismiss: () -> Unit,
    onEditCaptionClick: ((LightboxPhotoItem) -> Unit)? = null,
    onDeleteClick: ((LightboxPhotoItem) -> Unit)? = null,
    onOpenPlaceClick: ((LightboxPhotoItem) -> Unit)? = null
) {
    if (items.isEmpty()) return
    val safeInitial = initialIndex.coerceIn(0, items.lastIndex)
    val pagerState = rememberPagerState(initialPage = safeInitial, pageCount = { items.size })
    val currentItem = items.getOrNull(pagerState.currentPage) ?: items.first()
    var currentPageZoomed by remember(pagerState.currentPage) { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val view = LocalView.current
        DisposableEffect(view) {
            val window = (view.parent as? DialogWindowProvider)?.window
            val controller = window?.let { WindowCompat.getInsetsController(it, view) }
            val previousLightStatus = controller?.isAppearanceLightStatusBars
            val previousLightNav = controller?.isAppearanceLightNavigationBars
            controller?.isAppearanceLightStatusBars = false
            controller?.isAppearanceLightNavigationBars = false
            onDispose {
                if (previousLightStatus != null) controller.isAppearanceLightStatusBars = previousLightStatus
                if (previousLightNav != null) controller.isAppearanceLightNavigationBars = previousLightNav
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.96f))
        ) {
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = !currentPageZoomed,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val item = items[page]
                ZoomableLightboxPage(
                    item = item,
                    onZoomStateChanged = { zoomed ->
                        if (page == pagerState.currentPage) {
                            currentPageZoomed = zoomed
                        }
                    }
                )
            }

            // Top bar with page counter & owner/close actions
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent)
                        )
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (items.size > 1) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "${pagerState.currentPage + 1} / ${items.size}",
                            fontFamily = Lato,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = White,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (currentItem.isOwnedByCurrentUser && onEditCaptionClick != null) {
                        IconButton(
                            onClick = { onEditCaptionClick(currentItem) },
                            colors = IconButtonDefaults.iconButtonColors(
                                containerColor = Color.White.copy(alpha = 0.18f),
                                contentColor = White
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Edit keterangan foto",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    if (currentItem.isOwnedByCurrentUser && onDeleteClick != null) {
                        IconButton(
                            onClick = { onDeleteClick(currentItem) },
                            colors = IconButtonDefaults.iconButtonColors(
                                containerColor = ErrorRedDark.copy(alpha = 0.28f),
                                contentColor = White
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = "Hapus foto",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        colors = IconButtonDefaults.iconButtonColors(
                            containerColor = Color.White.copy(alpha = 0.18f),
                            contentColor = White
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Tutup pratinjau foto",
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // Bottom metadata overlay (shown when uploader or caption exists)
            val hasMetadata = !currentItem.uploaderName.isNullOrBlank() ||
                !currentItem.caption.isNullOrBlank() ||
                !currentItem.placeName.isNullOrBlank() ||
                (currentItem.isOwnedByCurrentUser && onEditCaptionClick != null)
            if (hasMetadata) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomStart)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))
                            )
                        )
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 18.dp)
                ) {
                    if (!currentItem.uploaderName.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            JelajahKotaUserAvatar(
                                avatarUrl = currentItem.uploaderAvatarUrl,
                                fullName = currentItem.uploaderName,
                                size = 34.dp,
                                contentDescription = null
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = currentItem.uploaderName,
                                    fontFamily = Lato,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!currentItem.dateLabel.isNullOrBlank()) {
                                    Text(
                                        text = currentItem.dateLabel,
                                        fontFamily = Lato,
                                        fontSize = 12.sp,
                                        color = White.copy(alpha = 0.72f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    if (!currentItem.placeName.isNullOrBlank() && onOpenPlaceClick != null) {
                        Surface(
                            onClick = { onOpenPlaceClick(currentItem) },
                            shape = RoundedCornerShape(10.dp),
                            color = Color.White.copy(alpha = 0.16f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Place,
                                    contentDescription = null,
                                    tint = White,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Lihat Destinasi: ${currentItem.placeName}",
                                    fontFamily = Lato,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    if (!currentItem.caption.isNullOrBlank()) {
                        Text(
                            text = currentItem.caption,
                            fontFamily = Lato,
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            color = White.copy(alpha = 0.94f)
                        )
                    } else if (currentItem.isOwnedByCurrentUser && onEditCaptionClick != null) {
                        Text(
                            text = "Tambah keterangan foto...",
                            fontFamily = Lato,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = White.copy(alpha = 0.78f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(role = Role.Button) { onEditCaptionClick(currentItem) }
                                .padding(horizontal = 8.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ZoomableLightboxPage(
    item: LightboxPhotoItem,
    onZoomStateChanged: (Boolean) -> Unit
) {
    val context = LocalContext.current
    var scale by remember(item.id) { mutableFloatStateOf(1f) }
    var offset by remember(item.id) { mutableStateOf(Offset.Zero) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    val cleanUrl = item.imageUrl?.trim().takeIf { !it.isNullOrBlank() && !it.startsWith("local://") }
    val modelData: Any? = cleanUrl ?: item.fallbackResId.takeIf { it != 0 }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { containerSize = it }
            .pointerInput(item.id) {
                detectTapGestures(
                    onDoubleTap = {
                        if (scale > 1.05f) {
                            scale = 1f
                            offset = Offset.Zero
                            onZoomStateChanged(false)
                        } else {
                            scale = 2.5f
                            onZoomStateChanged(true)
                        }
                    }
                )
            }
            .pointerInput(item.id) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val pointerCount = event.changes.count { it.pressed }
                        val zoomChange = event.calculateZoom()
                        val panChange = event.calculatePan()

                        if (pointerCount >= 2 || scale > 1.01f) {
                            val newScale = (scale * zoomChange).coerceIn(1f, 4f)
                            val maxX = ((newScale - 1f) * containerSize.width) / 2f
                            val maxY = ((newScale - 1f) * containerSize.height) / 2f
                            val newOffset = if (newScale > 1.01f) {
                                Offset(
                                    x = (offset.x + panChange.x).coerceIn(-maxX, maxX),
                                    y = (offset.y + panChange.y).coerceIn(-maxY, maxY)
                                )
                            } else {
                                Offset.Zero
                            }
                            scale = newScale
                            offset = newOffset
                            onZoomStateChanged(newScale > 1.01f)
                            if (pointerCount >= 2 || newScale > 1.01f) {
                                event.changes.forEach { it.consume() }
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
        contentAlignment = Alignment.Center
    ) {
        if (modelData == null) {
            BrokenPhotoPlaceholder()
        } else {
            val request = remember(context, modelData) {
                ImageRequest.Builder(context)
                    .data(modelData)
                    .crossfade(modelData is String)
                    .build()
            }
            SubcomposeAsyncImage(
                model = request,
                contentDescription = item.caption?.ifBlank { null } ?: item.uploaderName ?: "Foto destinasi",
                contentScale = ContentScale.Fit,
                loading = {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            color = White,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                },
                error = {
                    if (cleanUrl != null && item.fallbackResId != 0) {
                        JelajahKotaLocalImage(
                            drawableResId = item.fallbackResId,
                            contentDescription = item.caption ?: "Foto destinasi",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        BrokenPhotoPlaceholder()
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    }
            )
        }
    }
}

@Composable
private fun BrokenPhotoPlaceholder() {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .padding(24.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
    ) {
        Icon(
            imageVector = Icons.Rounded.BrokenImage,
            contentDescription = null,
            tint = White.copy(alpha = 0.65f),
            modifier = Modifier.size(44.dp)
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Foto gagal dimuat",
            fontFamily = Lato,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            color = White.copy(alpha = 0.85f)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Periksa koneksi internetmu lalu coba lagi.",
            fontFamily = Lato,
            fontSize = 12.sp,
            color = White.copy(alpha = 0.6f)
        )
    }
}
