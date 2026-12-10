package com.arvian.jelajahkota.feature.gallery

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arvian.jelajahkota.R
import com.arvian.jelajahkota.core.common.media.ImageCompressor
import com.arvian.jelajahkota.core.designsystem.component.AuthRequiredDialog
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaAsyncImage
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaOutlinedButton
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaTextField
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaTopAppBar
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaUserAvatar
import com.arvian.jelajahkota.core.designsystem.component.LightboxPhotoItem
import com.arvian.jelajahkota.core.designsystem.component.PhotoLightboxDialog
import com.arvian.jelajahkota.core.designsystem.theme.JosefinSans
import com.arvian.jelajahkota.core.designsystem.theme.Lato
import com.arvian.jelajahkota.core.designsystem.theme.White
import com.arvian.jelajahkota.core.domain.model.Place
import com.arvian.jelajahkota.core.domain.model.VisitorPhoto
import com.arvian.jelajahkota.navigation.AppSnackbarRequest
import com.arvian.jelajahkota.navigation.PendingPostAuthAction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class PendingUpload(
    val previewUri: Uri,
    val bytes: ByteArray,
    val mimeType: String
)

@Composable
fun PlaceGalleryRoute(
    viewModel: PlaceGalleryViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToSignIn: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
    onNavigateToPlaceDetail: ((String) -> Unit)? = null,
    pendingPostAuthAction: PendingPostAuthAction? = null,
    onSetPendingPostAuthAction: (PendingPostAuthAction?) -> Unit = {},
    onConsumePendingPostAuthAction: (PendingPostAuthAction) -> Boolean = { false },
    onShowSnackbar: (AppSnackbarRequest) -> Unit = { onShowMessage(it.message) }
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var pendingUpload by remember { mutableStateOf<PendingUpload?>(null) }
    var isPreparingPhoto by remember { mutableStateOf(false) }
    var showAuthPrompt by remember { mutableStateOf(false) }

    BackHandler(enabled = uiState.isUploading || isPreparingPhoto) {
        onShowMessage("Mohon tunggu hingga proses unggah foto selesai.")
    }

    LaunchedEffect(uiState.actionMessage) {
        val message = uiState.actionMessage ?: return@LaunchedEffect
        viewModel.consumeActionMessage()
        onShowMessage(message)
    }

    LaunchedEffect(uiState.errorMessage) {
        val error = uiState.errorMessage ?: return@LaunchedEffect
        if (uiState.dialogErrorMessage == null && uiState.uploadErrorMessage == null) {
            viewModel.clearError()
            onShowSnackbar(
                AppSnackbarRequest(
                    message = error,
                    actionLabel = "Coba Lagi",
                    onAction = viewModel::refresh
                )
            )
        }
    }

    LaunchedEffect(uiState.uploadSuccess) {
        if (uiState.uploadSuccess) {
            pendingUpload = null
            viewModel.consumeUploadSuccess()
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isPreparingPhoto = true
                try {
                    val prepared = withContext(Dispatchers.IO) {
                        ImageCompressor.prepareFromUri(
                            contentResolver = context.contentResolver,
                            uri = uri,
                            maxDimensionPx = ImageCompressor.GALLERY_MAX_DIMENSION_PX,
                            targetMaxBytes = ImageCompressor.GALLERY_MAX_BYTES
                        )
                    }
                    prepared.fold(
                        onSuccess = { upload ->
                            viewModel.clearUploadError()
                            pendingUpload = PendingUpload(uri, upload.bytes, upload.mimeType)
                        },
                        onFailure = { error ->
                            viewModel.reportError(error.message ?: "Gagal memproses foto yang dipilih.")
                        }
                    )
                } finally {
                    isPreparingPhoto = false
                }
            }
        }
    }

    // Resume Guest's interrupted "Unggah Foto" intent right after signing in.
    LaunchedEffect(uiState.isLoggedIn, pendingPostAuthAction, uiState.placeId) {
        if (!uiState.isLoggedIn) return@LaunchedEffect
        val pending = pendingPostAuthAction as? PendingPostAuthAction.OpenUploadPhoto ?: return@LaunchedEffect
        if (pending.placeId == uiState.placeId && onConsumePendingPostAuthAction(pending)) {
            photoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }
    }

    PlaceGalleryScreen(
        uiState = uiState,
        isPreparingPhoto = isPreparingPhoto,
        onNavigateBack = {
            if (uiState.isUploading || isPreparingPhoto) {
                onShowMessage("Mohon tunggu hingga proses unggah foto selesai.")
            } else {
                onNavigateBack()
            }
        },
        onRefresh = viewModel::refresh,
        onLoadMore = viewModel::loadMore,
        onToggleMineOnly = viewModel::setShowMineOnly,
        onSelectPlaceFilter = viewModel::selectPlaceFilter,
        onOpenPlaceDetail = onNavigateToPlaceDetail,
        onUploadClick = {
            if (uiState.isLoggedIn) {
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            } else {
                showAuthPrompt = true
            }
        },
        onUpdateCaption = viewModel::updateCaption,
        onConsumeEditCaptionSuccess = viewModel::consumeEditCaptionSuccess,
        onConsumeDeleteSuccess = viewModel::consumeDeleteSuccess,
        onDismissError = viewModel::clearError,
        onDeletePhoto = viewModel::deletePhoto,
        modifier = modifier
    )

    if (showAuthPrompt) {
        AuthRequiredDialog(
            actionLabel = "mengunggah foto ke galeri pengunjung",
            onConfirmSignIn = {
                showAuthPrompt = false
                onSetPendingPostAuthAction(PendingPostAuthAction.OpenUploadPhoto(uiState.placeId))
                onNavigateToSignIn()
            },
            onDismiss = { showAuthPrompt = false }
        )
    }

    val draft = pendingUpload
    if (draft != null) {
        UploadCaptionDialog(
            previewUri = draft.previewUri,
            requiresPlaceSelection = uiState.isGlobalMode,
            availablePlaces = uiState.availablePlaces,
            initialPlaceId = uiState.selectedPlaceFilterId ?: uiState.placeId.ifBlank { null },
            isUploading = uiState.isUploading,
            errorMessage = uiState.uploadErrorMessage,
            onClearError = viewModel::clearUploadError,
            onDismiss = {
                if (!uiState.isUploading) {
                    viewModel.clearUploadError()
                    pendingUpload = null
                }
            },
            onConfirm = { targetPlaceId, caption ->
                viewModel.uploadPhoto(
                    bytes = draft.bytes,
                    declaredMimeType = draft.mimeType,
                    caption = caption,
                    targetPlaceId = targetPlaceId
                )
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaceGalleryScreen(
    uiState: PlaceGalleryUiState,
    onNavigateBack: () -> Unit,
    onUploadClick: () -> Unit,
    onDeletePhoto: (VisitorPhoto) -> Unit,
    modifier: Modifier = Modifier,
    isPreparingPhoto: Boolean = false,
    onRefresh: () -> Unit = {},
    onLoadMore: () -> Unit = {},
    onToggleMineOnly: (Boolean) -> Unit = {},
    onSelectPlaceFilter: (String?) -> Unit = {},
    onOpenPlaceDetail: ((String) -> Unit)? = null,
    onUpdateCaption: (photoId: String, caption: String) -> Unit = { _, _ -> },
    onConsumeEditCaptionSuccess: () -> Unit = {},
    onConsumeDeleteSuccess: () -> Unit = {},
    onDismissError: () -> Unit = {}
) {
    val colorScheme = MaterialTheme.colorScheme
    var selectedPhotoId by rememberSaveable { mutableStateOf<String?>(null) }
    var photoPendingEditId by rememberSaveable { mutableStateOf<String?>(null) }
    var photoPendingDeletionId by rememberSaveable { mutableStateOf<String?>(null) }
    val visiblePhotos = uiState.displayedPhotos

    val selectedIndex = remember(selectedPhotoId, visiblePhotos) {
        selectedPhotoId?.let { id -> visiblePhotos.indexOfFirst { it.id == id }.takeIf { it >= 0 } }
    }
    val photoPendingEdit = remember(photoPendingEditId, uiState.photos) {
        photoPendingEditId?.let { id -> uiState.photos.firstOrNull { it.id == id } }
    }
    val photoPendingDeletion = remember(photoPendingDeletionId, uiState.photos) {
        photoPendingDeletionId?.let { id -> uiState.photos.firstOrNull { it.id == id } }
    }

    LaunchedEffect(uiState.editCaptionSuccess) {
        if (uiState.editCaptionSuccess) {
            photoPendingEditId = null
            onConsumeEditCaptionSuccess()
        }
    }

    LaunchedEffect(uiState.deleteSuccess) {
        if (uiState.deleteSuccess) {
            if (selectedPhotoId == photoPendingDeletionId) {
                selectedPhotoId = null
            }
            photoPendingDeletionId = null
            onConsumeDeleteSuccess()
        }
    }

    val topBarSubtitle = remember(uiState.isGlobalMode, uiState.placeName, visiblePhotos.size) {
        when {
            !uiState.isGlobalMode -> uiState.placeName.takeIf { it.isNotBlank() }
            visiblePhotos.isNotEmpty() -> "${visiblePhotos.size} momen dari sesama wisatawan"
            else -> "Momen dari berbagai destinasi"
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = colorScheme.background,
            topBar = {
                JelajahKotaTopAppBar(
                    title = stringResource(R.string.gallery_title),
                    subtitle = topBarSubtitle,
                    onNavigateBack = onNavigateBack
                )
            },
            floatingActionButton = {
                val busy = uiState.isUploading || isPreparingPhoto
                ExtendedFloatingActionButton(
                    onClick = { if (!busy) onUploadClick() },
                    containerColor = colorScheme.primary,
                    contentColor = colorScheme.onPrimary,
                    icon = {
                        if (busy) {
                            CircularProgressIndicator(
                                color = colorScheme.onPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.AddAPhoto,
                                contentDescription = stringResource(R.string.gallery_upload)
                            )
                        }
                    },
                    text = {
                        Text(
                            text = when {
                                isPreparingPhoto -> "Memproses..."
                                uiState.isUploading -> stringResource(R.string.gallery_uploading)
                                else -> stringResource(R.string.gallery_upload)
                            },
                            fontFamily = Lato,
                            fontWeight = FontWeight.Bold
                        )
                    }
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (uiState.isGlobalMode) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp, bottom = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (uiState.isLoggedIn) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = !uiState.showMineOnly,
                                    onClick = { onToggleMineOnly(false) },
                                    label = {
                                        Text(
                                            text = "Semua Foto",
                                            fontFamily = Lato,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                )
                                FilterChip(
                                    selected = uiState.showMineOnly,
                                    onClick = { onToggleMineOnly(true) },
                                    label = {
                                        Text(
                                            text = "Foto Saya",
                                            fontFamily = Lato,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                )
                            }
                        }

                        if (uiState.availablePlaces.isNotEmpty()) {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                item(key = "filter_all_places") {
                                    FilterChip(
                                        selected = uiState.selectedPlaceFilterId.isNullOrBlank(),
                                        onClick = { onSelectPlaceFilter(null) },
                                        label = {
                                            Text(
                                                text = "Semua Destinasi",
                                                fontFamily = Lato,
                                                fontSize = 12.sp
                                            )
                                        }
                                    )
                                }
                                items(uiState.availablePlaces, key = { "filter_${it.id}" }) { place ->
                                    FilterChip(
                                        selected = uiState.selectedPlaceFilterId == place.id,
                                        onClick = { onSelectPlaceFilter(place.id) },
                                        label = {
                                            Text(
                                                text = place.name,
                                                fontFamily = Lato,
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                PullToRefreshBox(
                    isRefreshing = uiState.isRefreshing,
                    onRefresh = onRefresh,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    if (uiState.isLoading) {
                        CircularProgressIndicator(
                            color = colorScheme.primary,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    } else if (visiblePhotos.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(CircleShape)
                                    .background(colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PhotoLibrary,
                                    contentDescription = null,
                                    tint = colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = when {
                                    uiState.showMineOnly -> "Belum Ada Foto yang Kamu Unggah"
                                    !uiState.selectedPlaceFilterId.isNullOrBlank() -> "Belum Ada Foto di Destinasi Ini"
                                    else -> "Belum Ada Foto Pengunjung"
                                },
                                fontFamily = JosefinSans,
                                fontWeight = FontWeight.Bold,
                                fontSize = 19.sp,
                                color = colorScheme.onBackground,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = if (uiState.isGlobalMode) {
                                    "Unggah foto perjalananmu dan pilih destinasi agar bisa dilihat pengguna lain."
                                } else {
                                    "Bagikan momen terbaikmu saat berkunjung ke destinasi ini."
                                },
                                fontFamily = Lato,
                                fontSize = 13.sp,
                                lineHeight = 19.sp,
                                color = colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            item(span = { GridItemSpan(2) }, key = "gallery_count_header") {
                                Text(
                                    text = "${visiblePhotos.size} foto pengunjung",
                                    fontFamily = Lato,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(bottom = 2.dp)
                                )
                            }
                            items(visiblePhotos, key = { it.id }) { photo ->
                                val isOwner = uiState.currentUser != null && photo.userId == uiState.currentUser.id
                                val placeLabel = if (uiState.isGlobalMode) {
                                    photo.placeName.ifBlank { uiState.placeNameLookup[photo.placeId].orEmpty() }
                                } else {
                                    null
                                }
                                VisitorPhotoCard(
                                    photo = photo,
                                    placeBadge = placeLabel?.takeIf { it.isNotBlank() },
                                    isOwner = isOwner,
                                    onClick = { selectedPhotoId = photo.id },
                                    onDeleteClick = { photoPendingDeletionId = photo.id }
                                )
                            }

                            if (uiState.hasMore) {
                                item(key = "load_more_photos", span = { GridItemSpan(maxLineSpan) }) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (uiState.isLoadingMore) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(24.dp),
                                                strokeWidth = 2.5.dp,
                                                color = colorScheme.primary
                                            )
                                        } else {
                                            JelajahKotaOutlinedButton(
                                                text = "Muat Foto Lainnya",
                                                onClick = onLoadMore
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Photo compression progress overlay
        if (isPreparingPhoto) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f)),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colorScheme.surface
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.5.dp,
                            color = colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Text(
                            text = "Memproses foto...",
                            fontFamily = Lato,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }

    if (selectedIndex != null && visiblePhotos.isNotEmpty()) {
        val currentUserId = uiState.currentUser?.id
        val lightboxItems = remember(visiblePhotos, currentUserId, uiState.isGlobalMode, uiState.placeNameLookup) {
            visiblePhotos.map { photo ->
                val dateLabel = if (photo.isEdited && photo.createdAtLabel.isNotBlank()) {
                    "${photo.createdAtLabel} (diedit)"
                } else {
                    photo.createdAtLabel.takeIf { it.isNotBlank() }
                }
                val resolvedPlaceName = if (uiState.isGlobalMode) {
                    photo.placeName.ifBlank { uiState.placeNameLookup[photo.placeId].orEmpty() }.takeIf { it.isNotBlank() }
                } else {
                    null
                }
                LightboxPhotoItem(
                    id = photo.id,
                    imageUrl = photo.imageUrl,
                    fallbackResId = photo.fallbackResId,
                    uploaderName = photo.uploaderName,
                    uploaderAvatarUrl = photo.uploaderAvatarUrl,
                    dateLabel = dateLabel,
                    caption = photo.caption,
                    placeId = photo.placeId,
                    placeName = resolvedPlaceName,
                    isOwnedByCurrentUser = currentUserId != null && photo.userId == currentUserId
                )
            }
        }

        PhotoLightboxDialog(
            items = lightboxItems,
            initialIndex = selectedIndex,
            onDismiss = { selectedPhotoId = null },
            onEditCaptionClick = { item ->
                onDismissError()
                photoPendingEditId = item.id
            },
            onDeleteClick = { item ->
                // Keep Lightbox open behind the confirmation dialog in case the user cancels.
                photoPendingDeletionId = item.id
            },
            onOpenPlaceClick = if (uiState.isGlobalMode && onOpenPlaceDetail != null) {
                { item ->
                    val targetId = item.placeId?.takeIf { it.isNotBlank() }
                    if (targetId != null) {
                        selectedPhotoId = null
                        onOpenPlaceDetail(targetId)
                    }
                }
            } else {
                null
            }
        )
    }

    if (photoPendingEdit != null) {
        EditPhotoCaptionDialog(
            initialCaption = photoPendingEdit.caption,
            isSaving = uiState.isSavingCaption,
            errorMessage = uiState.dialogErrorMessage,
            onClearError = onDismissError,
            onDismiss = {
                if (!uiState.isSavingCaption) {
                    onDismissError()
                    photoPendingEditId = null
                }
            },
            onSave = { caption -> onUpdateCaption(photoPendingEdit.id, caption) }
        )
    }

    if (photoPendingDeletion != null) {
        AlertDialog(
            onDismissRequest = {
                if (!uiState.isDeleting) {
                    photoPendingDeletionId = null
                }
            },
            containerColor = colorScheme.surface,
            titleContentColor = colorScheme.onSurface,
            textContentColor = colorScheme.onSurfaceVariant,
            title = {
                Text(
                    text = "Hapus Foto",
                    fontFamily = JosefinSans,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Yakin ingin menghapus foto ini dari galeri pengunjung?",
                    fontFamily = Lato,
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !uiState.isDeleting,
                    onClick = { onDeletePhoto(photoPendingDeletion) }
                ) {
                    if (uiState.isDeleting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = colorScheme.error
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = if (uiState.isDeleting) "Menghapus..." else stringResource(R.string.action_delete),
                        fontFamily = Lato,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !uiState.isDeleting,
                    onClick = { photoPendingDeletionId = null }
                ) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        fontFamily = Lato,
                        color = colorScheme.onSurface
                    )
                }
            }
        )
    }
}

@Composable
private fun VisitorPhotoCard(
    photo: VisitorPhoto,
    isOwner: Boolean,
    onClick: () -> Unit,
    onDeleteClick: () -> Unit,
    placeBadge: String? = null
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = colorScheme.surfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(0.88f)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            JelajahKotaAsyncImage(
                imageUrl = photo.imageUrl,
                fallbackResId = photo.fallbackResId,
                contentDescription = photo.caption.ifBlank { "Foto oleh ${photo.uploaderName}" },
                contentScale = ContentScale.Crop,
                showBrokenIconOnError = true,
                modifier = Modifier.fillMaxSize()
            )

            if (!placeBadge.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color.Black.copy(alpha = 0.62f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 8.dp, top = 8.dp, end = if (isOwner) 46.dp else 8.dp)
                ) {
                    Text(
                        text = placeBadge,
                        fontFamily = Lato,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.80f))
                        )
                    )
                    .padding(10.dp)
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        JelajahKotaUserAvatar(
                            avatarUrl = photo.uploaderAvatarUrl,
                            fullName = photo.uploaderName,
                            size = 22.dp,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = photo.uploaderName,
                            fontFamily = Lato,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (photo.caption.isNotBlank()) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = photo.caption,
                            fontFamily = Lato,
                            fontSize = 10.sp,
                            color = White.copy(alpha = 0.88f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (isOwner) {
                IconButton(
                    onClick = onDeleteClick,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(48.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.58f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Hapus foto saya",
                            tint = White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EditPhotoCaptionDialog(
    initialCaption: String,
    isSaving: Boolean,
    errorMessage: String?,
    onClearError: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    var caption by rememberSaveable(initialCaption) { mutableStateOf(initialCaption) }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        containerColor = colorScheme.surface,
        titleContentColor = colorScheme.onSurface,
        title = {
            Text(
                text = "Edit Keterangan Foto",
                fontFamily = JosefinSans,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                JelajahKotaTextField(
                    value = caption,
                    onValueChange = {
                        if (it.length <= VisitorPhoto.MAX_CAPTION_LENGTH) {
                            caption = it
                            onClearError()
                        }
                    },
                    label = "Keterangan (opsional)",
                    placeholder = "Ceritakan momen di balik foto ini...",
                    singleLine = false,
                    enabled = !isSaving,
                    supportingText = "${caption.length}/${VisitorPhoto.MAX_CAPTION_LENGTH}"
                )
                if (!errorMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = errorMessage,
                        fontFamily = Lato,
                        fontSize = 12.sp,
                        color = colorScheme.error,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isSaving,
                onClick = { onSave(caption) }
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = if (isSaving) "Menyimpan..." else stringResource(R.string.action_save),
                    fontFamily = Lato,
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.primary
                )
            }
        },
        dismissButton = {
            TextButton(enabled = !isSaving, onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.action_cancel),
                    fontFamily = Lato,
                    color = colorScheme.onSurfaceVariant
                )
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UploadCaptionDialog(
    previewUri: Uri,
    requiresPlaceSelection: Boolean,
    availablePlaces: List<Place>,
    initialPlaceId: String?,
    isUploading: Boolean,
    errorMessage: String?,
    onClearError: () -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (targetPlaceId: String, caption: String) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    var caption by rememberSaveable { mutableStateOf("") }
    var selectedPlaceId by rememberSaveable(initialPlaceId) {
        mutableStateOf(initialPlaceId.orEmpty())
    }
    var dropdownExpanded by remember { mutableStateOf(false) }
    val selectedPlaceName = remember(selectedPlaceId, availablePlaces) {
        availablePlaces.firstOrNull { it.id == selectedPlaceId }?.name.orEmpty()
    }

    AlertDialog(
        onDismissRequest = { if (!isUploading) onDismiss() },
        containerColor = colorScheme.surface,
        titleContentColor = colorScheme.onSurface,
        title = {
            Text(
                text = "Unggah Foto Pengunjung",
                fontFamily = JosefinSans,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                JelajahKotaAsyncImage(
                    imageUrl = previewUri.toString(),
                    fallbackResId = R.drawable.img_destination_photo,
                    contentDescription = "Pratinjau foto",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                        .clip(RoundedCornerShape(14.dp))
                )
                if (requiresPlaceSelection) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Pilih Destinasi *",
                        fontFamily = Lato,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    ExposedDropdownMenuBox(
                        expanded = dropdownExpanded,
                        onExpandedChange = {
                            if (!isUploading && availablePlaces.isNotEmpty()) {
                                dropdownExpanded = !dropdownExpanded
                            }
                        }
                    ) {
                        OutlinedTextField(
                            value = selectedPlaceName,
                            onValueChange = {},
                            readOnly = true,
                            enabled = !isUploading,
                            singleLine = true,
                            placeholder = {
                                Text(
                                    text = "Pilih lokasi foto...",
                                    fontFamily = Lato,
                                    fontSize = 13.sp,
                                    color = colorScheme.onSurfaceVariant
                                )
                            },
                            textStyle = TextStyle(fontFamily = Lato, fontSize = 13.sp, color = colorScheme.onSurface),
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = dropdownExpanded) },
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = colorScheme.primary,
                                unfocusedBorderColor = colorScheme.outlineVariant,
                                focusedContainerColor = colorScheme.surfaceVariant,
                                unfocusedContainerColor = colorScheme.surfaceVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled = !isUploading)
                        )
                        ExposedDropdownMenu(
                            expanded = dropdownExpanded,
                            onDismissRequest = { dropdownExpanded = false }
                        ) {
                            availablePlaces.forEach { place ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = place.name,
                                            fontFamily = Lato,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    onClick = {
                                        selectedPlaceId = place.id
                                        dropdownExpanded = false
                                        onClearError()
                                    }
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                JelajahKotaTextField(
                    value = caption,
                    onValueChange = {
                        if (it.length <= VisitorPhoto.MAX_CAPTION_LENGTH) {
                            caption = it
                            onClearError()
                        }
                    },
                    label = "Keterangan (opsional)",
                    placeholder = "Ceritakan momen di balik foto ini...",
                    singleLine = false,
                    enabled = !isUploading,
                    supportingText = "${caption.length}/${VisitorPhoto.MAX_CAPTION_LENGTH}"
                )
                if (!errorMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = errorMessage,
                        fontFamily = Lato,
                        fontSize = 12.sp,
                        color = colorScheme.error,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isUploading && (!requiresPlaceSelection || selectedPlaceId.isNotBlank()),
                onClick = { onConfirm(selectedPlaceId, caption) }
            ) {
                if (isUploading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = if (isUploading) "Mengunggah..." else "Unggah",
                    fontFamily = Lato,
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.primary
                )
            }
        },
        dismissButton = {
            TextButton(enabled = !isUploading, onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.action_cancel),
                    fontFamily = Lato,
                    color = colorScheme.onSurfaceVariant
                )
            }
        }
    )
}
