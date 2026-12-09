package com.arvian.jelajahkota.feature.gallery

import android.net.Uri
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arvian.jelajahkota.R
import com.arvian.jelajahkota.core.common.media.ImageCompressor
import com.arvian.jelajahkota.core.designsystem.component.AuthRequiredDialog
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaAsyncImage
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaOutlinedButton
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaTextField
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaTopAppBar
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaUserAvatar
import com.arvian.jelajahkota.core.designsystem.theme.JosefinSans
import com.arvian.jelajahkota.core.designsystem.theme.Lato
import com.arvian.jelajahkota.core.designsystem.theme.White
import com.arvian.jelajahkota.core.domain.model.VisitorPhoto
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
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var pendingUpload by remember { mutableStateOf<PendingUpload?>(null) }
    var showAuthPrompt by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.actionMessage) {
        val message = uiState.actionMessage
        if (message != null) {
            viewModel.consumeActionMessage()
            onShowMessage(message)
        }
    }

    LaunchedEffect(uiState.errorMessage) {
        val error = uiState.errorMessage
        if (error != null && uiState.dialogErrorMessage == null) {
            viewModel.clearError()
            onShowMessage(error)
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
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
                        pendingUpload = PendingUpload(uri, upload.bytes, upload.mimeType)
                    },
                    onFailure = { error ->
                        viewModel.reportError(error.message ?: "Gagal memproses foto yang dipilih.")
                    }
                )
            }
        }
    }

    PlaceGalleryScreen(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onRefresh = viewModel::refresh,
        onLoadMore = viewModel::loadMore,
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
        onDismissError = viewModel::clearError,
        onDeletePhoto = viewModel::deletePhoto,
        modifier = modifier
    )

    if (showAuthPrompt) {
        AuthRequiredDialog(
            actionLabel = "mengunggah foto ke galeri pengunjung",
            onConfirmSignIn = {
                showAuthPrompt = false
                onNavigateToSignIn()
            },
            onDismiss = { showAuthPrompt = false }
        )
    }

    val draft = pendingUpload
    if (draft != null) {
        UploadCaptionDialog(
            previewUri = draft.previewUri,
            onDismiss = { pendingUpload = null },
            onConfirm = { caption ->
                pendingUpload = null
                viewModel.uploadPhoto(
                    bytes = draft.bytes,
                    declaredMimeType = draft.mimeType,
                    caption = caption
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
    onRefresh: () -> Unit = {},
    onLoadMore: () -> Unit = {},
    onUpdateCaption: (photoId: String, caption: String) -> Unit = { _, _ -> },
    onConsumeEditCaptionSuccess: () -> Unit = {},
    onDismissError: () -> Unit = {}
) {
    val colorScheme = MaterialTheme.colorScheme
    var selectedPhotoId by remember { mutableStateOf<String?>(null) }
    var photoPendingEdit by remember { mutableStateOf<VisitorPhoto?>(null) }
    var photoPendingDeletion by remember { mutableStateOf<VisitorPhoto?>(null) }

    val selectedPhoto = remember(selectedPhotoId, uiState.photos) {
        selectedPhotoId?.let { id -> uiState.photos.firstOrNull { it.id == id } }
    }

    LaunchedEffect(uiState.editCaptionSuccess) {
        if (uiState.editCaptionSuccess) {
            photoPendingEdit = null
            onConsumeEditCaptionSuccess()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = colorScheme.background,
        topBar = {
            JelajahKotaTopAppBar(
                title = if (uiState.placeName.isNotBlank()) "Galeri • ${uiState.placeName}" else stringResource(R.string.gallery_title),
                onNavigateBack = onNavigateBack
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { if (!uiState.isUploading) onUploadClick() },
                containerColor = colorScheme.primary,
                contentColor = colorScheme.onPrimary,
                icon = {
                    if (uiState.isUploading) {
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
                        text = stringResource(if (uiState.isUploading) R.string.gallery_uploading else R.string.gallery_upload),
                        fontFamily = Lato,
                        fontWeight = FontWeight.Bold
                    )
                }
            )
        }
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (uiState.isLoading) {
                CircularProgressIndicator(
                    color = colorScheme.primary,
                    modifier = Modifier.align(Alignment.Center)
                )
            } else if (uiState.photos.isEmpty()) {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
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
                        text = "Belum Ada Foto Pengunjung",
                        fontFamily = JosefinSans,
                        fontWeight = FontWeight.Bold,
                        fontSize = 19.sp,
                        color = colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Jadilah yang pertama membagikan momen terbaikmu di destinasi ini! Foto besar otomatis dioptimalkan sebelum diunggah.",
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
                    items(uiState.photos, key = { it.id }) { photo ->
                        val isOwner = uiState.currentUser != null && photo.userId == uiState.currentUser.id
                        VisitorPhotoCard(
                            photo = photo,
                            isOwner = isOwner,
                            onClick = { selectedPhotoId = photo.id },
                            onDeleteClick = { photoPendingDeletion = photo }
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

    if (selectedPhoto != null) {
        val isOwner = uiState.currentUser != null && selectedPhoto.userId == uiState.currentUser.id
        PhotoLightboxDialog(
            photo = selectedPhoto,
            isOwner = isOwner,
            onDismiss = { selectedPhotoId = null },
            onEditCaptionClick = {
                onDismissError()
                photoPendingEdit = selectedPhoto
            },
            onDeleteClick = {
                selectedPhotoId = null
                photoPendingDeletion = selectedPhoto
            }
        )
    }

    val toEdit = photoPendingEdit
    if (toEdit != null) {
        EditPhotoCaptionDialog(
            initialCaption = toEdit.caption,
            isSaving = uiState.isSavingCaption,
            errorMessage = uiState.dialogErrorMessage,
            onDismiss = {
                if (!uiState.isSavingCaption) {
                    onDismissError()
                    photoPendingEdit = null
                }
            },
            onSave = { caption -> onUpdateCaption(toEdit.id, caption) }
        )
    }

    val toDelete = photoPendingDeletion
    if (toDelete != null) {
        AlertDialog(
            onDismissRequest = { photoPendingDeletion = null },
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
                    onClick = {
                        onDeletePhoto(toDelete)
                        photoPendingDeletion = null
                    }
                ) {
                    Text(
                        text = stringResource(R.string.action_delete),
                        fontFamily = Lato,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { photoPendingDeletion = null }) {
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
    onDeleteClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colorScheme.surfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(0.88f)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            JelajahKotaAsyncImage(
                imageUrl = photo.imageUrl,
                fallbackResId = photo.fallbackResId,
                contentDescription = photo.caption.ifBlank { "Foto oleh ${photo.uploaderName}" },
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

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
                            size = 18.dp,
                            contentDescription = photo.uploaderName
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
                        .padding(6.dp)
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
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

@Composable
private fun PhotoLightboxDialog(
    photo: VisitorPhoto,
    isOwner: Boolean,
    onDismiss: () -> Unit,
    onEditCaptionClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.94f))
        ) {
            JelajahKotaAsyncImage(
                imageUrl = photo.imageUrl,
                fallbackResId = photo.fallbackResId,
                contentDescription = photo.caption.ifBlank { "Foto pengunjung" },
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(vertical = 72.dp, horizontal = 12.dp)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(16.dp),
                horizontalArrangement = Arrangement.End
            ) {
                if (isOwner) {
                    IconButton(
                        onClick = onEditCaptionClick,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.16f))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit keterangan foto",
                            tint = White
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    IconButton(
                        onClick = onDeleteClick,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.16f))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Hapus foto",
                            tint = White
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Tutup",
                        tint = White
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(Color.Black.copy(alpha = 0.72f))
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        JelajahKotaUserAvatar(
                            avatarUrl = photo.uploaderAvatarUrl,
                            fullName = photo.uploaderName,
                            size = 34.dp,
                            contentDescription = photo.uploaderName
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = photo.uploaderName,
                                fontFamily = Lato,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (photo.createdAtLabel.isNotBlank()) {
                                val meta = if (photo.isEdited) {
                                    "${photo.createdAtLabel} • Diedit"
                                } else {
                                    photo.createdAtLabel
                                }
                                Text(
                                    text = meta,
                                    fontFamily = Lato,
                                    fontSize = 11.sp,
                                    color = White.copy(alpha = 0.75f)
                                )
                            }
                        }
                    }
                }
                if (photo.caption.isNotBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = photo.caption,
                        fontFamily = Lato,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = White.copy(alpha = 0.92f)
                    )
                } else if (isOwner) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Tambah keterangan foto...",
                        fontFamily = Lato,
                        fontSize = 12.sp,
                        color = White.copy(alpha = 0.65f),
                        modifier = Modifier.clickable(onClick = onEditCaptionClick)
                    )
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
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    var caption by remember(initialCaption) { mutableStateOf(initialCaption) }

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
            Column(modifier = Modifier.fillMaxWidth()) {
                JelajahKotaTextField(
                    value = caption,
                    onValueChange = { if (it.length <= VisitorPhoto.MAX_CAPTION_LENGTH) caption = it },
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
                        color = colorScheme.error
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

@Composable
private fun UploadCaptionDialog(
    previewUri: Uri,
    onDismiss: () -> Unit,
    onConfirm: (caption: String) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    var caption by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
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
            Column(modifier = Modifier.fillMaxWidth()) {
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
                Spacer(modifier = Modifier.height(14.dp))
                JelajahKotaTextField(
                    value = caption,
                    onValueChange = { if (it.length <= VisitorPhoto.MAX_CAPTION_LENGTH) caption = it },
                    label = "Keterangan (opsional)",
                    placeholder = "Ceritakan momen di balik foto ini...",
                    singleLine = false,
                    supportingText = "${caption.length}/${VisitorPhoto.MAX_CAPTION_LENGTH}"
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(caption) }) {
                Text(
                    text = stringResource(R.string.gallery_upload),
                    fontFamily = Lato,
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.primary
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.action_cancel),
                    fontFamily = Lato,
                    color = colorScheme.onSurfaceVariant
                )
            }
        }
    )
}
