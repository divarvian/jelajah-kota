package com.arvian.jelajahkota.feature.places

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arvian.jelajahkota.R
import com.arvian.jelajahkota.core.common.media.ImageCompressor
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaAsyncImage
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaPrimaryButton
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaTextField
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaTopAppBar
import com.arvian.jelajahkota.core.designsystem.theme.JosefinSans
import com.arvian.jelajahkota.core.designsystem.theme.Lato
import com.arvian.jelajahkota.core.domain.validation.PlaceValidator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun PlaceFormRoute(
    viewModel: PlaceFormViewModel,
    onNavigateBack: () -> Unit,
    onSaved: (message: String) -> Unit,
    onDeleted: (message: String) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var previewCoverUri by remember { mutableStateOf<Uri?>(null) }
    var isPreparingCover by remember { mutableStateOf(false) }
    var showDiscardDialog by rememberSaveable { mutableStateOf(false) }

    val handleBack = {
        when {
            uiState.isSaving || uiState.isDeleting || isPreparingCover ->
                onShowMessage("Mohon tunggu hingga proses selesai.")
            uiState.hasChanges -> showDiscardDialog = true
            else -> onNavigateBack()
        }
    }

    BackHandler(onBack = handleBack)

    LaunchedEffect(uiState.savedPlaceName) {
        val name = uiState.savedPlaceName ?: return@LaunchedEffect
        val isEdit = uiState.savedIsEdit
        viewModel.consumeSaved()
        val msg = if (isEdit) "$name berhasil diperbarui." else "$name berhasil ditambahkan ke katalog."
        onSaved(msg)
    }

    LaunchedEffect(uiState.deletedSuccess) {
        if (uiState.deletedSuccess) {
            viewModel.consumeDeleted()
            onDeleted("Destinasi berhasil dihapus dari katalog.")
        }
    }

    LaunchedEffect(uiState.errorMessage) {
        val err = uiState.errorMessage ?: return@LaunchedEffect
        viewModel.consumeErrorMessage()
        onShowMessage(err)
    }

    val coverPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isPreparingCover = true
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
                        onSuccess = { result ->
                            previewCoverUri = uri
                            viewModel.setPendingCoverImage(result.bytes, result.mimeType)
                        },
                        onFailure = { error ->
                            viewModel.reportError(error.message ?: "Gagal memproses foto sampul.")
                        }
                    )
                } finally {
                    isPreparingCover = false
                }
            }
        }
    }

    PlaceFormScreen(
        uiState = uiState,
        previewCoverUri = previewCoverUri,
        isPreparingCover = isPreparingCover,
        onNavigateBack = handleBack,
        onPickCoverClick = {
            if (!isPreparingCover && !uiState.isSaving) {
                coverPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            }
        },
        onClearPendingCover = {
            previewCoverUri = null
            viewModel.clearPendingCoverImage()
        },
        onNameChange = viewModel::onNameChange,
        onCitySelected = viewModel::onCitySelected,
        onCategorySelected = viewModel::onCategorySelected,
        onLocationChange = viewModel::onLocationChange,
        onDistrictChange = viewModel::onDistrictChange,
        onDescriptionChange = viewModel::onDescriptionChange,
        onToggleFacility = viewModel::toggleFacility,
        onCustomFacilityDraftChange = viewModel::onCustomFacilityDraftChange,
        onAddCustomFacility = viewModel::addCustomFacility,
        onMinDurationChange = viewModel::onMinDurationChange,
        onMaxDurationChange = viewModel::onMaxDurationChange,
        onTicketPriceAmountChange = viewModel::onTicketPriceAmountChange,
        onTicketPriceTextChange = viewModel::onTicketPriceTextChange,
        onOpeningHoursChange = viewModel::onOpeningHoursChange,
        onOperationalDaysChange = viewModel::onOperationalDaysChange,
        onLatitudeChange = viewModel::onLatitudeChange,
        onLongitudeChange = viewModel::onLongitudeChange,
        onPopularChange = viewModel::onPopularChange,
        onPublishedChange = viewModel::onPublishedChange,
        onSaveClick = viewModel::save,
        onConfirmDelete = viewModel::deleteCurrentPlace,
        onConfirmUnpublishFallback = viewModel::unpublishCurrentPlace,
        onDismissArchiveFallback = viewModel::dismissArchiveFallbackDialog,
        modifier = modifier
    )

    if (showDiscardDialog) {
        val colorScheme = MaterialTheme.colorScheme
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            containerColor = colorScheme.surface,
            title = {
                Text(
                    text = "Batalkan Perubahan?",
                    fontFamily = JosefinSans,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Perubahan yang belum disimpan akan hilang jika kamu keluar dari halaman ini.",
                    fontFamily = Lato,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardDialog = false
                        onNavigateBack()
                    }
                ) {
                    Text(
                        text = "Keluar",
                        fontFamily = Lato,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) {
                    Text("Lanjut Mengisi", fontFamily = Lato, color = colorScheme.onSurfaceVariant)
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PlaceFormScreen(
    uiState: PlaceFormUiState,
    previewCoverUri: Uri?,
    isPreparingCover: Boolean,
    onNavigateBack: () -> Unit,
    onPickCoverClick: () -> Unit,
    onClearPendingCover: () -> Unit,
    onNameChange: (String) -> Unit,
    onCitySelected: (String) -> Unit,
    onCategorySelected: (String) -> Unit,
    onLocationChange: (String) -> Unit,
    onDistrictChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onToggleFacility: (String) -> Unit,
    onCustomFacilityDraftChange: (String) -> Unit,
    onAddCustomFacility: () -> Unit,
    onMinDurationChange: (String) -> Unit,
    onMaxDurationChange: (String) -> Unit,
    onTicketPriceAmountChange: (String) -> Unit,
    onTicketPriceTextChange: (String) -> Unit,
    onOpeningHoursChange: (String) -> Unit,
    onOperationalDaysChange: (String) -> Unit,
    onLatitudeChange: (String) -> Unit,
    onLongitudeChange: (String) -> Unit,
    onPopularChange: (Boolean) -> Unit,
    onPublishedChange: (Boolean) -> Unit,
    onSaveClick: () -> Unit,
    onConfirmDelete: () -> Unit,
    onConfirmUnpublishFallback: () -> Unit,
    onDismissArchiveFallback: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val busy = uiState.isSaving || uiState.isDeleting || isPreparingCover
    var cityDropdownExpanded by remember { mutableStateOf(false) }
    var categoryDropdownExpanded by remember { mutableStateOf(false) }
    var showDeleteDialog by rememberSaveable { mutableStateOf(false) }
    val errors = uiState.fieldErrors

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colorScheme.background)
            .imePadding()
    ) {
        JelajahKotaTopAppBar(
            title = if (uiState.isEditMode) "Edit Tempat" else "Tambah Tempat",
            onNavigateBack = onNavigateBack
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

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Cover Image Picker
            Text(
                text = "Foto Sampul",
                fontFamily = Lato,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = colorScheme.onSurface
            )
            val coverSource = previewCoverUri?.toString() ?: uiState.existingImageUrl
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(enabled = !busy, role = Role.Button, onClick = onPickCoverClick)
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    if (!coverSource.isNullOrBlank()) {
                        JelajahKotaAsyncImage(
                            imageUrl = coverSource,
                            fallbackResId = R.drawable.img_destination_photo,
                            contentDescription = "Pratinjau foto sampul",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = colorScheme.surface.copy(alpha = 0.88f),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(10.dp)
                        ) {
                            Text(
                                text = "Ganti Foto",
                                fontFamily = Lato,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.AddPhotoAlternate,
                                contentDescription = null,
                                tint = colorScheme.primary,
                                modifier = Modifier.size(34.dp)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Pilih Foto Sampul dari Galeri",
                                fontFamily = Lato,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = colorScheme.primary
                            )
                            Text(
                                text = "Format JPEG, PNG, atau WebP (maks. 5 MB)",
                                fontFamily = Lato,
                                fontSize = 11.sp,
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (isPreparingCover) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(colorScheme.scrim.copy(alpha = 0.4f)),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = colorScheme.onPrimary)
                        }
                    }
                }
            }
            if (uiState.hasPendingCoverUpload && !busy) {
                TextButton(onClick = onClearPendingCover) {
                    Text(
                        text = "Batal ganti foto baru",
                        fontFamily = Lato,
                        fontSize = 12.sp,
                        color = colorScheme.onSurfaceVariant
                    )
                }
            }

            JelajahKotaTextField(
                value = uiState.name,
                onValueChange = onNameChange,
                label = "Nama Tempat *",
                placeholder = "Contoh: Alun-Alun Kota Malang",
                singleLine = true,
                enabled = !busy,
                isError = errors.nameError != null,
                errorMessage = errors.nameError,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
            )

            // City Dropdown
            FormDropdownField(
                label = "Wilayah *",
                selectedText = uiState.selectedCityName,
                expanded = cityDropdownExpanded,
                enabled = !busy && uiState.cities.isNotEmpty(),
                errorMessage = errors.cityError,
                onExpandedChange = { cityDropdownExpanded = it }
            ) {
                uiState.cities.forEach { city ->
                    DropdownMenuItem(
                        text = { Text(city.name, fontFamily = Lato) },
                        onClick = {
                            onCitySelected(city.id)
                            cityDropdownExpanded = false
                        }
                    )
                }
            }

            // Category Dropdown
            FormDropdownField(
                label = "Kategori *",
                selectedText = uiState.selectedCategoryName,
                expanded = categoryDropdownExpanded,
                enabled = !busy && uiState.categories.isNotEmpty(),
                errorMessage = errors.categoryError,
                onExpandedChange = { categoryDropdownExpanded = it }
            ) {
                uiState.categories.forEach { category ->
                    DropdownMenuItem(
                        text = { Text(category.name, fontFamily = Lato) },
                        onClick = {
                            onCategorySelected(category.id)
                            categoryDropdownExpanded = false
                        }
                    )
                }
            }

            JelajahKotaTextField(
                value = uiState.location,
                onValueChange = onLocationChange,
                label = "Alamat Lengkap *",
                placeholder = "Jl. Merdeka Selatan, Kiduldalem, Kota Malang",
                singleLine = true,
                enabled = !busy,
                isError = errors.locationError != null,
                errorMessage = errors.locationError,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
            )

            JelajahKotaTextField(
                value = uiState.district,
                onValueChange = onDistrictChange,
                label = "Kecamatan",
                placeholder = "Contoh: Kec. Klojen",
                singleLine = true,
                enabled = !busy,
                isError = errors.districtError != null,
                errorMessage = errors.districtError,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
            )

            JelajahKotaTextField(
                value = uiState.description,
                onValueChange = onDescriptionChange,
                label = "Deskripsi Singkat *",
                placeholder = "Ceritakan daya tarik dan informasi penting tempat ini...",
                singleLine = false,
                maxLines = 6,
                enabled = !busy,
                isError = errors.descriptionError != null,
                errorMessage = errors.descriptionError,
                supportingText = "${uiState.description.length}/${PlaceValidator.MAX_DESCRIPTION_LENGTH}"
            )

            // Facilities multi-select chips + custom add
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Fasilitas (${uiState.facilities.size}/${PlaceValidator.MAX_FACILITIES})",
                    fontFamily = Lato,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = colorScheme.onSurface
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    uiState.allFacilityOptions.forEach { facility ->
                        val selected = uiState.facilities.any { it.equals(facility, ignoreCase = true) }
                        FilterChip(
                            selected = selected,
                            enabled = !busy,
                            onClick = { onToggleFacility(facility) },
                            leadingIcon = if (selected) {
                                {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else {
                                null
                            },
                            label = { Text(facility, fontFamily = Lato, fontSize = 12.sp) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    JelajahKotaTextField(
                        value = uiState.customFacilityDraft,
                        onValueChange = onCustomFacilityDraftChange,
                        placeholder = "Tambah fasilitas lain...",
                        singleLine = true,
                        enabled = !busy,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { onAddCustomFacility() }),
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        enabled = !busy && uiState.customFacilityDraft.isNotBlank(),
                        onClick = onAddCustomFacility,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Tambah fasilitas",
                            tint = colorScheme.primary
                        )
                    }
                }
            }

            // Duration min / max
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                JelajahKotaTextField(
                    value = uiState.minDurationRaw,
                    onValueChange = onMinDurationChange,
                    label = "Durasi Min (menit)",
                    placeholder = "60",
                    singleLine = true,
                    enabled = !busy,
                    isError = errors.durationError != null,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier.weight(1f)
                )
                JelajahKotaTextField(
                    value = uiState.maxDurationRaw,
                    onValueChange = onMaxDurationChange,
                    label = "Durasi Maks (menit)",
                    placeholder = "120",
                    singleLine = true,
                    enabled = !busy,
                    isError = errors.durationError != null,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier.weight(1f)
                )
            }
            if (!errors.durationError.isNullOrBlank()) {
                Text(
                    text = errors.durationError,
                    fontFamily = Lato,
                    fontSize = 12.sp,
                    color = colorScheme.error
                )
            }

            // Ticket price amount + display label
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                JelajahKotaTextField(
                    value = uiState.ticketPriceAmountRaw,
                    onValueChange = onTicketPriceAmountChange,
                    label = "Tiket (Rp)",
                    placeholder = "0 jika gratis",
                    singleLine = true,
                    enabled = !busy,
                    isError = errors.ticketPriceError != null,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier.weight(1f)
                )
                JelajahKotaTextField(
                    value = uiState.ticketPriceText,
                    onValueChange = onTicketPriceTextChange,
                    label = "Label Harga (opsional)",
                    placeholder = "Rp 5.000 / orang",
                    singleLine = true,
                    enabled = !busy,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    modifier = Modifier.weight(1.3f)
                )
            }
            if (!errors.ticketPriceError.isNullOrBlank()) {
                Text(
                    text = errors.ticketPriceError,
                    fontFamily = Lato,
                    fontSize = 12.sp,
                    color = colorScheme.error
                )
            }

            JelajahKotaTextField(
                value = uiState.openingHours,
                onValueChange = onOpeningHoursChange,
                label = "Jam Operasional *",
                placeholder = "Contoh: 08.00 - 17.00 WIB",
                singleLine = true,
                enabled = !busy,
                isError = errors.openingHoursError != null,
                errorMessage = errors.openingHoursError,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
            )

            JelajahKotaTextField(
                value = uiState.operationalDays,
                onValueChange = onOperationalDaysChange,
                label = "Hari Operasional",
                placeholder = "Setiap Hari (Senin - Minggu)",
                singleLine = true,
                enabled = !busy,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
            )

            // Paired optional coordinates
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                JelajahKotaTextField(
                    value = uiState.latitudeRaw,
                    onValueChange = onLatitudeChange,
                    label = "Latitude (opsional)",
                    placeholder = "-7.982613",
                    singleLine = true,
                    enabled = !busy,
                    isError = errors.coordinatesError != null,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier.weight(1f)
                )
                JelajahKotaTextField(
                    value = uiState.longitudeRaw,
                    onValueChange = onLongitudeChange,
                    label = "Longitude (opsional)",
                    placeholder = "112.630820",
                    singleLine = true,
                    enabled = !busy,
                    isError = errors.coordinatesError != null,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Done
                    ),
                    modifier = Modifier.weight(1f)
                )
            }
            if (!errors.coordinatesError.isNullOrBlank()) {
                Text(
                    text = errors.coordinatesError,
                    fontFamily = Lato,
                    fontSize = 12.sp,
                    color = colorScheme.error
                )
            }

            // Publication switches
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Tandai sebagai Populer",
                                fontFamily = Lato,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = colorScheme.onSurface
                            )
                            Text(
                                text = "Tampilkan pada bagian Destinasi Populer di Beranda",
                                fontFamily = Lato,
                                fontSize = 11.sp,
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = uiState.isPopular,
                            enabled = !busy,
                            onCheckedChange = onPopularChange
                        )
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Publikasikan ke Katalog",
                                fontFamily = Lato,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = colorScheme.onSurface
                            )
                            Text(
                                text = "Nonaktifkan untuk menyimpan sementara sebagai draft",
                                fontFamily = Lato,
                                fontSize = 11.sp,
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = uiState.isPublished,
                            enabled = !busy,
                            onCheckedChange = onPublishedChange
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            JelajahKotaPrimaryButton(
                text = if (uiState.isEditMode) "Simpan Perubahan" else "Simpan Tempat",
                isLoading = uiState.isSaving,
                enabled = !busy,
                onClick = onSaveClick
            )

            if (uiState.isEditMode) {
                OutlinedButton(
                    onClick = { showDeleteDialog = true },
                    enabled = !busy,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, colorScheme.error.copy(alpha = 0.6f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colorScheme.error),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    if (uiState.isDeleting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = colorScheme.error
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    } else {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = if (uiState.isDeleting) "Menghapus..." else "Hapus Tempat",
                        fontFamily = Lato,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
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
                    text = "Yakin ingin menghapus ${uiState.name.ifBlank { "tempat ini" }} secara permanen?",
                    fontFamily = Lato,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        onConfirmDelete()
                    }
                ) {
                    Text("Hapus", fontFamily = Lato, fontWeight = FontWeight.Bold, color = colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Batal", fontFamily = Lato, color = colorScheme.onSurfaceVariant)
                }
            }
        )
    }

    if (uiState.showArchiveFallbackDialog) {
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
                    text = "Tempat ini masih memiliki ulasan, rencana kunjungan, atau foto pengunjung. Nonaktifkan publikasi agar disembunyikan dari pengguna tanpa menghapus data terkait.",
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FormDropdownField(
    label: String,
    selectedText: String,
    expanded: Boolean,
    enabled: Boolean,
    errorMessage: String?,
    onExpandedChange: (Boolean) -> Unit,
    menuContent: @Composable () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            fontFamily = Lato,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            color = colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(6.dp))
        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { if (enabled) onExpandedChange(!expanded) }
        ) {
            OutlinedTextField(
                value = selectedText,
                onValueChange = {},
                readOnly = true,
                enabled = enabled,
                singleLine = true,
                isError = !errorMessage.isNullOrBlank(),
                textStyle = TextStyle(fontFamily = Lato, fontSize = 14.sp, color = colorScheme.onSurface),
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colorScheme.primary,
                    unfocusedBorderColor = colorScheme.outlineVariant,
                    focusedContainerColor = colorScheme.surfaceVariant,
                    unfocusedContainerColor = colorScheme.surfaceVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled = enabled)
            )
            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { onExpandedChange(false) }
            ) {
                menuContent()
            }
        }
        if (!errorMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = errorMessage,
                fontFamily = Lato,
                fontSize = 12.sp,
                color = colorScheme.error,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
