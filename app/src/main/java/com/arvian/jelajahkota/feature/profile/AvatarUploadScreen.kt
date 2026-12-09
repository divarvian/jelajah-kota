package com.arvian.jelajahkota.feature.profile

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arvian.jelajahkota.core.common.media.ImageCompressor
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaAsyncImage
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaOutlinedButton
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaPrimaryButton
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaTopAppBar
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaUserAvatar
import com.arvian.jelajahkota.core.designsystem.theme.JelajahKotaTheme
import com.arvian.jelajahkota.core.designsystem.theme.JosefinSans
import com.arvian.jelajahkota.core.designsystem.theme.Lato
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class PendingAvatarDraft(
    val previewUri: Uri,
    val bytes: ByteArray,
    val mimeType: String
)

@Composable
fun AvatarUploadRoute(
    viewModel: ProfileViewModel,
    onNavigateBack: () -> Unit,
    onSaved: () -> Unit,
    modifier: Modifier = Modifier,
    onShowMessage: (String) -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var pendingDraft by remember { mutableStateOf<PendingAvatarDraft?>(null) }
    var isPreparingPhoto by remember { mutableStateOf(false) }

    BackHandler(enabled = uiState.isSaving || isPreparingPhoto) {
        onShowMessage("Mohon tunggu hingga pemrosesan foto selesai.")
    }

    LaunchedEffect(uiState.avatarUpdated) {
        if (uiState.avatarUpdated) {
            pendingDraft = null
            viewModel.consumeAvatarUpdated()
            onSaved()
        }
    }

    LaunchedEffect(uiState.avatarRemoved) {
        if (uiState.avatarRemoved) {
            pendingDraft = null
            viewModel.consumeAvatarRemoved()
            uiState.actionMessage?.let {
                viewModel.consumeActionMessage()
                onShowMessage(it)
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isPreparingPhoto = true
                viewModel.clearError()
                try {
                    val prepared = withContext(Dispatchers.IO) {
                        ImageCompressor.prepareFromUri(
                            contentResolver = context.contentResolver,
                            uri = uri,
                            maxDimensionPx = ImageCompressor.AVATAR_MAX_DIMENSION_PX,
                            targetMaxBytes = ImageCompressor.AVATAR_MAX_BYTES
                        )
                    }
                    prepared.fold(
                        onSuccess = { upload ->
                            pendingDraft = PendingAvatarDraft(
                                previewUri = uri,
                                bytes = upload.bytes,
                                mimeType = upload.mimeType
                            )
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

    AvatarUploadScreen(
        uiState = uiState,
        previewUri = pendingDraft?.previewUri,
        isPreparingPhoto = isPreparingPhoto,
        onPickPhotoClick = {
            if (!uiState.isSaving && !isPreparingPhoto) {
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            }
        },
        onSavePhotoClick = {
            val draft = pendingDraft ?: return@AvatarUploadScreen
            viewModel.uploadAvatarBytes(draft.bytes, draft.mimeType)
        },
        onCancelDraftClick = { pendingDraft = null },
        onRemovePhotoClick = viewModel::removeAvatar,
        onNavigateBack = {
            if (uiState.isSaving || isPreparingPhoto) {
                onShowMessage("Mohon tunggu hingga pemrosesan foto selesai.")
            } else {
                onNavigateBack()
            }
        },
        modifier = modifier
    )
}

@Composable
fun AvatarUploadScreen(
    uiState: ProfileUiState,
    onPickPhotoClick: () -> Unit,
    onSavePhotoClick: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    previewUri: Uri? = null,
    isPreparingPhoto: Boolean = false,
    onCancelDraftClick: () -> Unit = {},
    onRemovePhotoClick: () -> Unit = {}
) {
    val colorScheme = MaterialTheme.colorScheme
    var showRemoveConfirm by remember { mutableStateOf(false) }
    val isBusy = uiState.isSaving || isPreparingPhoto

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(colorScheme.background),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            JelajahKotaTopAppBar(
                title = "Ganti Foto Profil",
                onNavigateBack = onNavigateBack
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(36.dp))

                // Separate circular ripples for avatar preview & camera badge (zero square ripple)
                Box(
                    modifier = Modifier.size(164.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(156.dp)
                            .clip(CircleShape)
                            .clickable(enabled = !isBusy, role = Role.Button, onClick = onPickPhotoClick),
                        contentAlignment = Alignment.Center
                    ) {
                        if (previewUri != null) {
                            JelajahKotaAsyncImage(
                                imageUrl = previewUri.toString(),
                                fallbackResId = 0,
                                contentDescription = "Pratinjau foto profil baru",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(156.dp)
                                    .clip(CircleShape)
                                    .border(2.5.dp, colorScheme.primary, CircleShape)
                            )
                        } else {
                            JelajahKotaUserAvatar(
                                avatarUrl = uiState.user?.avatarUrl,
                                fullName = uiState.user?.fullName,
                                size = 156.dp,
                                showBorder = true,
                                contentDescription = "Avatar Pengguna"
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(colorScheme.primary)
                            .clickable(enabled = !isBusy, role = Role.Button, onClick = onPickPhotoClick),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.CameraAlt,
                            contentDescription = "Pilih Foto",
                            tint = colorScheme.onPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = if (previewUri != null) {
                        "Pratinjau foto baru siap disimpan. Ketuk \"Simpan Foto\" untuk menerapkan ke profil, ulasan, dan galeri Anda."
                    } else {
                        "Foto besar otomatis dioptimalkan (maks. 512px) • Perubahan langsung tampil di ulasan & galeri Anda."
                    },
                    fontFamily = Lato,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                if (uiState.errorMessage != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = uiState.errorMessage,
                        fontFamily = Lato,
                        fontSize = 13.sp,
                        color = colorScheme.error,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    )
                }

                Spacer(modifier = Modifier.height(32.dp))

                if (uiState.isSaving) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = colorScheme.primary)
                    }
                } else if (previewUri != null) {
                    JelajahKotaPrimaryButton(
                        text = "Simpan Foto",
                        onClick = onSavePhotoClick
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    JelajahKotaOutlinedButton(
                        text = "Pilih Foto Lain",
                        onClick = onPickPhotoClick
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    TextButton(onClick = onCancelDraftClick) {
                        Text(
                            text = "Batalkan Pilihan",
                            fontFamily = Lato,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    JelajahKotaPrimaryButton(
                        text = "Pilih Foto dari Galeri",
                        onClick = onPickPhotoClick,
                        enabled = !isPreparingPhoto
                    )

                    if (uiState.hasCustomAvatar) {
                        Spacer(modifier = Modifier.height(10.dp))
                        TextButton(
                            enabled = !isBusy,
                            onClick = { showRemoveConfirm = true }
                        ) {
                            Text(
                                text = "Hapus Foto Profil",
                                fontFamily = Lato,
                                fontWeight = FontWeight.Bold,
                                color = colorScheme.error
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }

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

    if (showRemoveConfirm) {
        AlertDialog(
            onDismissRequest = { showRemoveConfirm = false },
            containerColor = colorScheme.surface,
            title = {
                Text(
                    text = "Hapus Foto Profil",
                    fontFamily = JosefinSans,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Foto profil Anda akan dihapus dan diganti dengan inisial monogram nama Anda.",
                    fontFamily = Lato,
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRemoveConfirm = false
                        onRemovePhotoClick()
                    }
                ) {
                    Text(
                        text = "Hapus",
                        fontFamily = Lato,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showRemoveConfirm = false }) {
                    Text(text = "Batal", fontFamily = Lato)
                }
            }
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun AvatarUploadScreenPreview() {
    JelajahKotaTheme {
        AvatarUploadScreen(
            uiState = ProfileUiState(),
            onPickPhotoClick = {},
            onSavePhotoClick = {},
            onNavigateBack = {}
        )
    }
}
