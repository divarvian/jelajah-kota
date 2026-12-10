package com.arvian.jelajahkota.feature.places

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arvian.jelajahkota.core.designsystem.component.AuthRequiredDialog
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaAsyncImage
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaOutlinedButton
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaPrimaryButton
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaTopAppBar
import com.arvian.jelajahkota.core.designsystem.component.LightboxPhotoItem
import com.arvian.jelajahkota.core.designsystem.component.PhotoLightboxDialog
import com.arvian.jelajahkota.core.designsystem.component.RatingStarsBar
import com.arvian.jelajahkota.core.designsystem.component.formatRating
import com.arvian.jelajahkota.core.designsystem.theme.DarkText
import com.arvian.jelajahkota.core.designsystem.theme.HeartRed
import com.arvian.jelajahkota.core.designsystem.theme.JosefinSans
import com.arvian.jelajahkota.core.designsystem.theme.Lato
import com.arvian.jelajahkota.core.designsystem.theme.White
import com.arvian.jelajahkota.core.designsystem.theme.starAccentColor
import com.arvian.jelajahkota.navigation.AppSnackbarRequest
import com.arvian.jelajahkota.navigation.PendingPostAuthAction

@Composable
fun PlaceDetailRoute(
    viewModel: PlaceDetailViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToSchedule: () -> Unit,
    modifier: Modifier = Modifier,
    onNavigateToReviews: (String) -> Unit = {},
    onNavigateToGallery: ((String) -> Unit)? = null,
    onNavigateToEditPlace: ((String) -> Unit)? = null,
    onPlaceDeleted: () -> Unit = onNavigateBack,
    onNavigateToSignIn: () -> Unit = {},
    pendingPostAuthAction: PendingPostAuthAction? = null,
    onSetPendingPostAuthAction: (PendingPostAuthAction?) -> Unit = {},
    onConsumePendingPostAuthAction: (PendingPostAuthAction) -> Boolean = { false },
    onShowMessage: (String) -> Unit = {},
    onShowSnackbar: (AppSnackbarRequest) -> Unit = { onShowMessage(it.message) }
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var pendingAuthReason by remember { mutableStateOf<String?>(null) }
    var pendingActionToSave by remember { mutableStateOf<PendingPostAuthAction?>(null) }

    LaunchedEffect(uiState.errorMessage) {
        val error = uiState.errorMessage ?: return@LaunchedEffect
        viewModel.consumeErrorMessage()
        onShowSnackbar(
            AppSnackbarRequest(
                message = error,
                actionLabel = "Coba Lagi",
                onAction = viewModel::onRefresh
            )
        )
    }

    LaunchedEffect(uiState.statusMessage) {
        val msg = uiState.statusMessage ?: return@LaunchedEffect
        viewModel.consumeStatusMessage()
        onShowMessage(msg)
    }

    LaunchedEffect(uiState.deletedSuccess) {
        if (uiState.deletedSuccess) {
            viewModel.consumeDeletedSuccess()
            onShowMessage("Destinasi berhasil dihapus dari katalog.")
            onPlaceDeleted()
        }
    }

    // Resume interrupted Guest action automatically once authenticated.
    LaunchedEffect(uiState.isLoggedIn, pendingPostAuthAction, uiState.place?.id) {
        val placeId = uiState.place?.id ?: return@LaunchedEffect
        if (!uiState.isLoggedIn) return@LaunchedEffect
        when (val pending = pendingPostAuthAction) {
            is PendingPostAuthAction.ToggleFavorite -> {
                if (pending.placeId == placeId && onConsumePendingPostAuthAction(pending)) {
                    if (!uiState.isFavorite) {
                        viewModel.toggleFavorite()
                    }
                }
            }
            is PendingPostAuthAction.OpenSchedule -> {
                if (pending.placeId == placeId && onConsumePendingPostAuthAction(pending)) {
                    onNavigateToSchedule()
                }
            }
            else -> Unit
        }
    }

    PlaceDetailScreen(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onRefresh = viewModel::onRefresh,
        onToggleFavorite = {
            val placeId = uiState.place?.id ?: return@PlaceDetailScreen
            if (uiState.isLoggedIn) {
                viewModel.toggleFavorite()
            } else {
                pendingActionToSave = PendingPostAuthAction.ToggleFavorite(placeId)
                pendingAuthReason = "menyimpan destinasi ke daftar favorit"
            }
        },
        onToggleDescription = viewModel::toggleDescriptionExpanded,
        onShareClick = {
            val place = uiState.place ?: return@PlaceDetailScreen
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, place.name)
                putExtra(
                    Intent.EXTRA_TEXT,
                    "Yuk kunjungi ${place.name} di ${place.location}! Harga tiket: ${place.ticketPrice}. Temukan destinasi menarik lainnya di JelajahKota."
                )
            }
            runCatching {
                context.startActivity(Intent.createChooser(shareIntent, "Bagikan destinasi"))
            }.onFailure {
                onShowMessage("Tidak ada aplikasi untuk membagikan destinasi ini.")
            }
        },
        onPlanClick = {
            val placeId = uiState.place?.id ?: return@PlaceDetailScreen
            if (uiState.isLoggedIn) {
                onNavigateToSchedule()
            } else {
                pendingActionToSave = PendingPostAuthAction.OpenSchedule(placeId)
                pendingAuthReason = "menjadwalkan rencana kunjungan"
            }
        },
        onOpenMapsClick = {
            val place = uiState.place ?: return@PlaceDetailScreen
            val encodedName = Uri.encode(place.name)
            val geoUri = if (place.latitude != null && place.longitude != null) {
                "geo:${place.latitude},${place.longitude}?q=${place.latitude},${place.longitude}($encodedName)".toUri()
            } else {
                "geo:0,0?q=${Uri.encode("${place.name}, ${place.location}")}".toUri()
            }
            val mapIntent = Intent(Intent.ACTION_VIEW, geoUri)
            runCatching {
                context.startActivity(mapIntent)
            }.onFailure {
                val webUri = if (place.latitude != null && place.longitude != null) {
                    "https://www.google.com/maps/search/?api=1&query=${place.latitude},${place.longitude}".toUri()
                } else {
                    "https://www.google.com/maps/search/?api=1&query=$encodedName".toUri()
                }
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, webUri))
                }.onFailure {
                    onShowMessage("Tidak ada aplikasi peta atau peramban yang tersedia.")
                }
            }
        },
        onNavigateToReviews = { uiState.place?.id?.let(onNavigateToReviews) },
        onNavigateToGallery = onNavigateToGallery?.let { nav ->
            { uiState.place?.id?.let(nav) }
        },
        onEditPlaceClick = onNavigateToEditPlace?.let { nav ->
            { uiState.place?.id?.let(nav) }
        },
        onTogglePublishedClick = viewModel::togglePublished,
        onConfirmDeletePlace = viewModel::deletePlace,
        onConfirmUnpublishFallback = viewModel::unpublishAfterRestrict,
        onDismissArchiveFallback = viewModel::dismissArchiveFallbackDialog,
        modifier = modifier
    )

    val authReason = pendingAuthReason
    if (authReason != null) {
        AuthRequiredDialog(
            actionLabel = authReason,
            onConfirmSignIn = {
                onSetPendingPostAuthAction(pendingActionToSave)
                pendingAuthReason = null
                pendingActionToSave = null
                onNavigateToSignIn()
            },
            onDismiss = {
                pendingAuthReason = null
                pendingActionToSave = null
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PlaceDetailScreen(
    uiState: PlaceDetailUiState,
    onNavigateBack: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleDescription: () -> Unit,
    onShareClick: () -> Unit,
    onPlanClick: () -> Unit,
    modifier: Modifier = Modifier,
    onRefresh: () -> Unit = {},
    onOpenMapsClick: () -> Unit = {},
    onNavigateToReviews: () -> Unit = {},
    onNavigateToGallery: (() -> Unit)? = null,
    onEditPlaceClick: (() -> Unit)? = null,
    onTogglePublishedClick: () -> Unit = {},
    onConfirmDeletePlace: () -> Unit = {},
    onConfirmUnpublishFallback: () -> Unit = {},
    onDismissArchiveFallback: () -> Unit = {}
) {
    val place = uiState.place
    val colorScheme = MaterialTheme.colorScheme
    val starColor = starAccentColor()
    var lightboxStartIndex by rememberSaveable { mutableStateOf<Int?>(null) }
    var isDescriptionOverflowing by remember(place?.id, place?.description) { mutableStateOf(false) }
    var showAdminMenu by remember { mutableStateOf(false) }
    var showDeletePlaceDialog by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colorScheme.background)
    ) {
        JelajahKotaTopAppBar(
            title = "Detail Destinasi",
            onNavigateBack = onNavigateBack,
            actions = {
                if (place != null) {
                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (uiState.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                contentDescription = if (uiState.isFavorite) "Hapus dari favorit" else "Tambah ke favorit",
                                tint = if (uiState.isFavorite) HeartRed else colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = onShareClick,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = "Bagikan destinasi",
                                tint = colorScheme.onSurface,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    if (uiState.isAdmin && onEditPlaceClick != null) {
                        Box {
                            IconButton(
                                onClick = { showAdminMenu = true },
                                enabled = !uiState.isAdminActionBusy,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(colorScheme.surfaceVariant),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (uiState.isAdminActionBusy) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = colorScheme.primary
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.MoreVert,
                                            contentDescription = "Kelola destinasi",
                                            tint = colorScheme.onSurface,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }
                            }
                            DropdownMenu(
                                expanded = showAdminMenu,
                                onDismissRequest = { showAdminMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Edit Tempat", fontFamily = Lato) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.Edit,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    onClick = {
                                        showAdminMenu = false
                                        onEditPlaceClick()
                                    }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = if (place.isPublished) "Nonaktifkan Publikasi" else "Publikasikan",
                                            fontFamily = Lato
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (place.isPublished) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    onClick = {
                                        showAdminMenu = false
                                        onTogglePublishedClick()
                                    }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "Hapus Tempat",
                                            fontFamily = Lato,
                                            color = colorScheme.error
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = null,
                                            tint = colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    onClick = {
                                        showAdminMenu = false
                                        showDeletePlaceDialog = true
                                    }
                                )
                            }
                        }
                    }
                }
            }
        )

        if (uiState.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = colorScheme.primary)
            }
            return
        }

        if (place == null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "Destinasi Tidak Ditemukan",
                    fontFamily = JosefinSans,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Data destinasi belum tersedia atau sedang tidak terjangkau.",
                    fontFamily = Lato,
                    fontSize = 13.sp,
                    color = colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(18.dp))
                JelajahKotaPrimaryButton(
                    text = "Coba Lagi",
                    onClick = onRefresh,
                    modifier = Modifier.width(180.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                JelajahKotaOutlinedButton(
                    text = "Kembali",
                    onClick = onNavigateBack,
                    modifier = Modifier.width(180.dp)
                )
            }
            return
        }

        val galleryMedia = uiState.galleryMedia

        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                // Hero Image -> opens swipeable + pinch-zoomable official Lightbox
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(250.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .clickable(role = Role.Image) {
                            if (galleryMedia.isNotEmpty()) {
                                lightboxStartIndex = 0
                            }
                        }
                ) {
                    JelajahKotaAsyncImage(
                        imageUrl = place.imageUrl,
                        fallbackResId = place.imageResId,
                        contentDescription = "Foto utama ${place.name}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = DarkText.copy(alpha = 0.74f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CameraAlt,
                                contentDescription = null,
                                tint = White,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${galleryMedia.size} Foto Resmi",
                                fontFamily = Lato,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = White
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = colorScheme.primaryContainer
                        ) {
                            Text(
                                text = place.category,
                                fontFamily = Lato,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        if (!place.isPublished) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = colorScheme.errorContainer
                            ) {
                                Text(
                                    text = "Draft",
                                    fontFamily = Lato,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    val areaLabel = remember(place.district, place.city) {
                        listOf(place.district.trim(), place.city.trim())
                            .filter { it.isNotBlank() }
                            .joinToString(", ")
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = null,
                            tint = colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = areaLabel,
                            fontFamily = Lato,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = place.name,
                    fontFamily = JosefinSans,
                    fontWeight = FontWeight.Bold,
                    fontSize = 24.sp,
                    color = colorScheme.onBackground
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Uniform 3-Card Quick Info Row (Rating & Reviews | Duration | Ticket)
                // Opening hours are shown in full inside the Location & Operational card below.
                val ratingValue = if (uiState.reviewsCount > 0 && uiState.effectiveRating > 0.0) {
                    formatRating(uiState.effectiveRating.toFloat())
                } else {
                    "Baru"
                }
                val ratingLabel = if (uiState.reviewsCount > 0) {
                    "${uiState.reviewsCount} Ulasan"
                } else {
                    "Beri Ulasan"
                }
                val displayTicket = place.ticketPrice.substringBefore("/").substringBefore("(").trim()

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickInfoBadge(
                        icon = Icons.Default.Star,
                        iconTint = starColor,
                        value = ratingValue,
                        label = ratingLabel,
                        labelColor = colorScheme.primary,
                        isLabelBold = true,
                        onClick = onNavigateToReviews,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )

                    QuickInfoBadge(
                        icon = Icons.Rounded.Schedule,
                        iconTint = colorScheme.primary,
                        value = place.duration,
                        label = "Durasi",
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )

                    QuickInfoBadge(
                        icon = Icons.Rounded.ConfirmationNumber,
                        iconTint = colorScheme.primary,
                        value = displayTicket,
                        label = "Tiket",
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Location, Operational Schedule & Direct Google Maps Action Card
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = place.location,
                                    fontFamily = Lato,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    lineHeight = 17.sp,
                                    color = colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val distance = uiState.distanceLabel
                                if (!distance.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "$distance dari lokasimu",
                                        fontFamily = Lato,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = colorScheme.primary
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Surface(
                                onClick = onOpenMapsClick,
                                shape = RoundedCornerShape(12.dp),
                                color = colorScheme.primaryContainer,
                                modifier = Modifier.heightIn(min = 40.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Directions,
                                        contentDescription = "Buka rute di peta",
                                        tint = colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Peta",
                                        fontFamily = Lato,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }

                        if (place.operationalDays.isNotBlank() || place.openingHours.isNotBlank()) {
                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 10.dp),
                                thickness = 0.5.dp,
                                color = colorScheme.outlineVariant
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.CalendarToday,
                                    contentDescription = null,
                                    tint = colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                val scheduleText = listOf(
                                    place.operationalDays.trim(),
                                    place.openingHours.trim()
                                ).filter { it.isNotBlank() }.joinToString(", ")
                                Text(
                                    text = scheduleText,
                                    fontFamily = Lato,
                                    fontSize = 12.sp,
                                    color = colorScheme.onSurfaceVariant,
                                    lineHeight = 17.sp
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = "Tentang Tempat Ini",
                    fontFamily = JosefinSans,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = colorScheme.onBackground
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = place.description.ifEmpty {
                        "Deskripsi destinasi belum tersedia."
                    },
                    fontFamily = Lato,
                    fontSize = 14.sp,
                    lineHeight = 22.sp,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = if (uiState.isDescriptionExpanded) Int.MAX_VALUE else 3,
                    overflow = TextOverflow.Ellipsis,
                    onTextLayout = { result ->
                        if (!uiState.isDescriptionExpanded) {
                            isDescriptionOverflowing = result.hasVisualOverflow
                        }
                    }
                )

                if (isDescriptionOverflowing || uiState.isDescriptionExpanded) {
                    TextButton(
                        onClick = onToggleDescription,
                        contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (uiState.isDescriptionExpanded) "Lebih sedikit" else "Selengkapnya",
                            fontFamily = Lato,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = colorScheme.primary
                        )
                    }
                }

                if (place.facilities.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Fasilitas",
                        fontFamily = JosefinSans,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        place.facilities.forEach { facility ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, colorScheme.outlineVariant)
                            ) {
                                Text(
                                    text = facility,
                                    fontFamily = Lato,
                                    fontSize = 12.sp,
                                    color = colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Official Photo Gallery
                Text(
                    text = "Foto Destinasi",
                    fontFamily = JosefinSans,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = colorScheme.onBackground
                )

                Spacer(modifier = Modifier.height(10.dp))

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    itemsIndexed(galleryMedia, key = { _, media -> media.key }) { index, media ->
                        Box(
                            modifier = Modifier
                                .size(100.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable(role = Role.Image) { lightboxStartIndex = index }
                        ) {
                            JelajahKotaAsyncImage(
                                imageUrl = media.imageUrl,
                                fallbackResId = media.drawableResId,
                                contentDescription = "Foto ${index + 1} ${place.name}",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }

                // Separate honest link to Visitor Photo Gallery
                if (onNavigateToGallery != null) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Surface(
                        onClick = onNavigateToGallery,
                        shape = RoundedCornerShape(16.dp),
                        color = colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PhotoLibrary,
                                    contentDescription = null,
                                    tint = colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (uiState.visitorPhotosCount > 0) {
                                        "Galeri Pengunjung (${uiState.visitorPhotosCount} foto)"
                                    } else {
                                        "Galeri Pengunjung"
                                    },
                                    fontFamily = Lato,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = colorScheme.onSurface
                                )
                                Text(
                                    text = if (uiState.visitorPhotosCount > 0) {
                                        "Lihat foto dari sesama wisatawan atau unggah fotomu"
                                    } else {
                                        "Jadilah yang pertama membagikan foto dari tempat ini"
                                    },
                                    fontFamily = Lato,
                                    fontSize = 11.sp,
                                    color = colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Ulasan Pengguna",
                        fontFamily = JosefinSans,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = colorScheme.onBackground,
                        modifier = Modifier.weight(1f)
                    )

                    TextButton(
                        onClick = onNavigateToReviews,
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (uiState.reviewsCount > 0) {
                                "Lihat Semua (${uiState.reviewsCount})"
                            } else if (uiState.hasUserReview) {
                                "Edit Ulasan"
                            } else {
                                "Tulis Ulasan"
                            },
                            fontFamily = Lato,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = colorScheme.primary
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                val latestReview = uiState.latestReview
                Surface(
                    onClick = onNavigateToReviews,
                    shape = RoundedCornerShape(16.dp),
                    color = colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        if (latestReview != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = latestReview.authorName,
                                    fontFamily = Lato,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                RatingStarsBar(
                                    rating = latestReview.rating.toFloat(),
                                    starSize = 13.dp
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = latestReview.content,
                                fontFamily = Lato,
                                fontSize = 12.sp,
                                color = colorScheme.onSurfaceVariant,
                                lineHeight = 18.sp,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else {
                            Text(
                                text = "Belum ada ulasan untuk destinasi ini. Ketuk untuk menulis ulasan pertama.",
                                fontFamily = Lato,
                                fontSize = 12.sp,
                                color = colorScheme.onSurfaceVariant,
                                lineHeight = 18.sp
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(28.dp))
            }
        }

        // Fixed Sticky Bottom Bar — Surface extends cleanly behind navigation bar; inner Column applies insets.
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = colorScheme.surface,
            shadowElevation = 8.dp
        ) {
            Column(modifier = Modifier.navigationBarsPadding()) {
                HorizontalDivider(thickness = 0.5.dp, color = colorScheme.outlineVariant)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Harga Tiket",
                            fontFamily = Lato,
                            fontSize = 12.sp,
                            color = colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = place.ticketPrice,
                            fontFamily = JosefinSans,
                            fontWeight = FontWeight.Bold,
                            fontSize = if (place.ticketPrice.length > 20) 14.sp else 18.sp,
                            color = colorScheme.primary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Button(
                        onClick = onPlanClick,
                        shape = RoundedCornerShape(26.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colorScheme.primary,
                            contentColor = colorScheme.onPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = "Rencanakan",
                            fontFamily = Lato,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = colorScheme.onPrimary
                        )
                    }
                }
            }
        }
    }

    val activeLightboxIndex = lightboxStartIndex
    val lightboxMedia = uiState.galleryMedia
    if (activeLightboxIndex != null && place != null && lightboxMedia.isNotEmpty()) {
        val lightboxItems = remember(lightboxMedia, place.name) {
            lightboxMedia.map { media ->
                LightboxPhotoItem(
                    id = media.key,
                    imageUrl = media.imageUrl,
                    fallbackResId = media.drawableResId,
                    caption = place.name
                )
            }
        }
        PhotoLightboxDialog(
            items = lightboxItems,
            initialIndex = activeLightboxIndex,
            onDismiss = { lightboxStartIndex = null }
        )
    }

    if (showDeletePlaceDialog && place != null) {
        AlertDialog(
            onDismissRequest = { showDeletePlaceDialog = false },
            containerColor = colorScheme.surface,
            title = {
                Text(
                    text = "Hapus Destinasi",
                    fontFamily = JosefinSans,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Yakin ingin menghapus ${place.name} secara permanen?",
                    fontFamily = Lato,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeletePlaceDialog = false
                        onConfirmDeletePlace()
                    }
                ) {
                    Text("Hapus", fontFamily = Lato, fontWeight = FontWeight.Bold, color = colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeletePlaceDialog = false }) {
                    Text("Batal", fontFamily = Lato, color = colorScheme.onSurfaceVariant)
                }
            }
        )
    }

    if (uiState.showArchiveFallbackDialog && place != null) {
        AlertDialog(
            onDismissRequest = onDismissArchiveFallback,
            containerColor = colorScheme.surface,
            title = {
                Text(
                    text = "Tidak Dapat Dihapus Permanen",
                    fontFamily = JosefinSans,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "${place.name} masih memiliki ulasan, rencana kunjungan, atau foto pengunjung. Nonaktifkan publikasi agar disembunyikan dari pengguna tanpa menghapus data terkait.",
                    fontFamily = Lato,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
            },
            confirmButton = {
                TextButton(onClick = onConfirmUnpublishFallback) {
                    Text(
                        text = "Nonaktifkan Publikasi",
                        fontFamily = Lato,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.primary
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissArchiveFallback) {
                    Text("Tutup", fontFamily = Lato, color = colorScheme.onSurfaceVariant)
                }
            }
        )
    }
}

@Composable
private fun QuickInfoBadge(
    icon: ImageVector,
    iconTint: Color,
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    labelColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    isLabelBold: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val colorScheme = MaterialTheme.colorScheme
    val content: @Composable () -> Unit = {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 12.dp, horizontal = 8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = value.ifBlank { "-" },
                fontFamily = Lato,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                fontFamily = Lato,
                fontWeight = if (isLabelBold) FontWeight.Bold else FontWeight.Normal,
                fontSize = 11.sp,
                color = labelColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }

    if (onClick != null) {
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(16.dp),
            color = colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, colorScheme.outlineVariant),
            modifier = modifier
        ) {
            content()
        }
    } else {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, colorScheme.outlineVariant),
            modifier = modifier
        ) {
            content()
        }
    }
}
