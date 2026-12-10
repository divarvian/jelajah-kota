package com.arvian.jelajahkota.feature.places

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Map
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
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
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
import com.arvian.jelajahkota.core.designsystem.theme.White
import com.arvian.jelajahkota.core.domain.model.MAX_OFFICIAL_PLACE_PHOTOS
import com.arvian.jelajahkota.core.domain.validation.PlaceScheduleFormatter
import com.arvian.jelajahkota.core.domain.validation.PlaceValidator
import com.arvian.jelajahkota.core.domain.validation.ScheduleDay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private enum class ActiveTimePicker { OPEN, CLOSE }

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
    var isPreparingPhotos by remember { mutableStateOf(false) }
    var showDiscardDialog by rememberSaveable { mutableStateOf(false) }

    val handleBack = {
        when {
            uiState.mapPicker.isOpen -> viewModel.dismissMapPicker()
            uiState.isSaving || uiState.isDeleting || isPreparingPhotos ->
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

    LaunchedEffect(uiState.infoMessage) {
        val info = uiState.infoMessage ?: return@LaunchedEffect
        viewModel.consumeInfoMessage()
        onShowMessage(info)
    }

    LaunchedEffect(uiState.errorMessage) {
        val err = uiState.errorMessage ?: return@LaunchedEffect
        viewModel.consumeErrorMessage()
        onShowMessage(err)
    }

    val multiPhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(MAX_OFFICIAL_PLACE_PHOTOS)
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                isPreparingPhotos = true
                try {
                    val preparedList = mutableListOf<PendingPreparedPhoto>()
                    var failedCount = 0
                    withContext(Dispatchers.IO) {
                        uris.forEach { uri ->
                            val prepared = ImageCompressor.prepareFromUri(
                                contentResolver = context.contentResolver,
                                uri = uri,
                                maxDimensionPx = ImageCompressor.GALLERY_MAX_DIMENSION_PX,
                                targetMaxBytes = ImageCompressor.GALLERY_MAX_BYTES
                            )
                            prepared.fold(
                                onSuccess = { upload ->
                                    preparedList += PendingPreparedPhoto(
                                        previewUriString = uri.toString(),
                                        bytes = upload.bytes,
                                        mimeType = upload.mimeType
                                    )
                                },
                                onFailure = { failedCount++ }
                            )
                        }
                    }
                    viewModel.addPendingPhotos(preparedList, skippedCount = failedCount)
                } finally {
                    isPreparingPhotos = false
                }
            }
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.onLocationPermissionGrantedForMap()
        } else {
            onShowMessage("Izin lokasi ditolak. Kamu tetap bisa mencari atau menggeser peta manual.")
        }
    }

    PlaceFormScreen(
        uiState = uiState,
        isPreparingPhotos = isPreparingPhotos,
        onNavigateBack = handleBack,
        onAddPhotosClick = {
            if (!isPreparingPhotos && !uiState.isSaving) {
                if (uiState.remainingPhotoSlots <= 0) {
                    onShowMessage("Maksimal $MAX_OFFICIAL_PLACE_PHOTOS foto resmi per destinasi.")
                } else {
                    multiPhotoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                }
            }
        },
        onSetPhotoAsCover = viewModel::setPhotoAsCover,
        onMovePhotoLeft = viewModel::movePhotoLeft,
        onMovePhotoRight = viewModel::movePhotoRight,
        onRemovePhoto = viewModel::removePhoto,
        onNameChange = viewModel::onNameChange,
        onCitySelected = viewModel::onCitySelected,
        onCategorySelected = viewModel::onCategorySelected,
        onLocationChange = viewModel::onLocationChange,
        onDistrictChange = viewModel::onDistrictChange,
        onDescriptionChange = viewModel::onDescriptionChange,
        onToggleFacility = viewModel::toggleFacility,
        onCustomFacilityDraftChange = viewModel::onCustomFacilityDraftChange,
        onAddCustomFacility = viewModel::addCustomFacility,
        onSelectDaysPreset = viewModel::selectDaysPreset,
        onToggleOperationalDay = viewModel::toggleOperationalDay,
        onOperationalDaysNoteChange = viewModel::onOperationalDaysNoteChange,
        on24HoursChange = viewModel::on24HoursChange,
        onOpenTimeSelected = viewModel::onOpenTimeSelected,
        onCloseTimeSelected = viewModel::onCloseTimeSelected,
        onOpeningHoursNoteChange = viewModel::onOpeningHoursNoteChange,
        onApplyDurationPreset = viewModel::applyDurationPreset,
        onMinDurationChange = viewModel::onMinDurationChange,
        onMaxDurationChange = viewModel::onMaxDurationChange,
        onFreeTicketChange = viewModel::onFreeTicketChange,
        onTicketPriceAmountChange = viewModel::onTicketPriceAmountChange,
        onApplyTicketUnitSuffix = viewModel::applyTicketUnitSuffix,
        onTicketPriceTextChange = viewModel::onTicketPriceTextChange,
        onOpenMapPicker = viewModel::openMapPicker,
        onApplyLastPickedAddress = viewModel::applyLastPickedAddressToForm,
        onClearCoordinates = viewModel::clearCoordinates,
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

    if (uiState.mapPicker.isOpen) {
        PlaceMapPickerDialog(
            state = uiState.mapPicker,
            onDismiss = viewModel::dismissMapPicker,
            onSearchQueryChange = viewModel::onMapSearchQueryChange,
            onSubmitSearch = viewModel::submitMapSearch,
            onSelectSuggestion = viewModel::selectMapSearchSuggestion,
            onCenterMoved = viewModel::onMapCenterMoved,
            onMyLocationClick = {
                if (!viewModel.moveMapToDeviceLocation()) {
                    locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                }
            },
            onConfirm = viewModel::confirmPickedLocation
        )
    }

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
    isPreparingPhotos: Boolean,
    onNavigateBack: () -> Unit,
    onAddPhotosClick: () -> Unit,
    onSetPhotoAsCover: (String) -> Unit,
    onMovePhotoLeft: (String) -> Unit,
    onMovePhotoRight: (String) -> Unit,
    onRemovePhoto: (String) -> Unit,
    onNameChange: (String) -> Unit,
    onCitySelected: (String) -> Unit,
    onCategorySelected: (String) -> Unit,
    onLocationChange: (String) -> Unit,
    onDistrictChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onToggleFacility: (String) -> Unit,
    onCustomFacilityDraftChange: (String) -> Unit,
    onAddCustomFacility: () -> Unit,
    onSelectDaysPreset: (Set<ScheduleDay>) -> Unit,
    onToggleOperationalDay: (ScheduleDay) -> Unit,
    onOperationalDaysNoteChange: (String) -> Unit,
    on24HoursChange: (Boolean) -> Unit,
    onOpenTimeSelected: (Int, Int) -> Unit,
    onCloseTimeSelected: (Int, Int) -> Unit,
    onOpeningHoursNoteChange: (String) -> Unit,
    onApplyDurationPreset: (Int, Int) -> Unit,
    onMinDurationChange: (String) -> Unit,
    onMaxDurationChange: (String) -> Unit,
    onFreeTicketChange: (Boolean) -> Unit,
    onTicketPriceAmountChange: (String) -> Unit,
    onApplyTicketUnitSuffix: (String) -> Unit,
    onTicketPriceTextChange: (String) -> Unit,
    onOpenMapPicker: () -> Unit,
    onApplyLastPickedAddress: () -> Unit,
    onClearCoordinates: () -> Unit,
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
    val busy = uiState.isSaving || uiState.isDeleting || isPreparingPhotos
    var cityDropdownExpanded by remember { mutableStateOf(false) }
    var categoryDropdownExpanded by remember { mutableStateOf(false) }
    var showManualCoordinates by rememberSaveable { mutableStateOf(false) }
    var showCustomDuration by rememberSaveable { mutableStateOf(false) }
    var activeTimePicker by rememberSaveable { mutableStateOf<ActiveTimePicker?>(null) }
    var showDeleteDialog by rememberSaveable { mutableStateOf(false) }
    val errors = uiState.fieldErrors

    LaunchedEffect(errors.coordinatesError) {
        if (!errors.coordinatesError.isNullOrBlank()) showManualCoordinates = true
    }
    LaunchedEffect(errors.durationError) {
        if (!errors.durationError.isNullOrBlank()) showCustomDuration = true
    }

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
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Multi-Photo Official Gallery Section
            FormSectionCard(
                title = "Foto Resmi Destinasi",
                subtitle = "Maksimal $MAX_OFFICIAL_PLACE_PHOTOS foto. Urutan pertama otomatis jadi sampul utama.",
                trailingLabel = "${uiState.photos.size}/$MAX_OFFICIAL_PLACE_PHOTOS"
            ) {
                if (uiState.photos.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        border = BorderStroke(1.dp, colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(148.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(enabled = !busy, role = Role.Button, onClick = onAddPhotosClick)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (isPreparingPhotos) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(26.dp),
                                        strokeWidth = 2.5.dp,
                                        color = colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "Memproses foto...",
                                        fontFamily = Lato,
                                        fontSize = 12.sp,
                                        color = colorScheme.onSurfaceVariant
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
                                        text = "Pilih Foto dari Galeri",
                                        fontFamily = Lato,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = colorScheme.primary
                                    )
                                    Text(
                                        text = "Bisa pilih beberapa sekaligus (JPEG, PNG, WebP)",
                                        fontFamily = Lato,
                                        fontSize = 11.sp,
                                        color = colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                } else {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(vertical = 2.dp)
                    ) {
                        itemsIndexed(uiState.photos, key = { _, item -> item.id }) { index, photo ->
                            EditablePlacePhotoTile(
                                photo = photo,
                                isCover = index == 0,
                                canMoveLeft = index > 0 && !busy,
                                canMoveRight = index < uiState.photos.lastIndex && !busy,
                                enabled = !busy,
                                onSetAsCover = { onSetPhotoAsCover(photo.id) },
                                onMoveLeft = { onMovePhotoLeft(photo.id) },
                                onMoveRight = { onMovePhotoRight(photo.id) },
                                onRemove = { onRemovePhoto(photo.id) }
                            )
                        }
                        if (uiState.remainingPhotoSlots > 0) {
                            item(key = "add_more_official_photo") {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = colorScheme.primaryContainer.copy(alpha = 0.45f),
                                    border = BorderStroke(1.dp, colorScheme.primary.copy(alpha = 0.35f)),
                                    modifier = Modifier
                                        .size(width = 116.dp, height = 152.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable(enabled = !busy, role = Role.Button, onClick = onAddPhotosClick)
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(10.dp)) {
                                        if (isPreparingPhotos) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(22.dp),
                                                strokeWidth = 2.2.dp,
                                                color = colorScheme.primary
                                            )
                                        } else {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Icon(
                                                    imageVector = Icons.Default.AddPhotoAlternate,
                                                    contentDescription = "Tambah foto",
                                                    tint = colorScheme.primary,
                                                    modifier = Modifier.size(26.dp)
                                                )
                                                Spacer(modifier = Modifier.height(6.dp))
                                                Text(
                                                    text = "Tambah Foto",
                                                    fontFamily = Lato,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 11.sp,
                                                    color = colorScheme.primary,
                                                    textAlign = TextAlign.Center
                                                )
                                                Text(
                                                    text = "Sisa ${uiState.remainingPhotoSlots}",
                                                    fontFamily = Lato,
                                                    fontSize = 10.sp,
                                                    color = colorScheme.onSurfaceVariant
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

            // 2. Basic Info Section
            FormSectionCard(title = "Informasi Dasar") {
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
            }

            // 3. Location & Interactive Map Picker Section
            FormSectionCard(
                title = "Lokasi & Peta",
                subtitle = "Cari nama tempat atau geser pin di peta agar rute navigasi akurat."
            ) {
                val coords = uiState.parsedCoordinates
                Surface(
                    onClick = onOpenMapPicker,
                    enabled = !busy,
                    shape = RoundedCornerShape(14.dp),
                    color = if (coords != null) {
                        colorScheme.primaryContainer.copy(alpha = 0.45f)
                    } else {
                        colorScheme.surfaceVariant.copy(alpha = 0.7f)
                    },
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (coords != null) colorScheme.primary.copy(alpha = 0.45f) else colorScheme.outlineVariant
                    ),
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
                                .size(40.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (coords != null) Icons.Default.LocationOn else Icons.Rounded.Map,
                                contentDescription = null,
                                tint = colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (coords != null) "Titik Lokasi Terpasang" else "Pilih Lokasi di Peta",
                                fontFamily = Lato,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = colorScheme.onSurface
                            )
                            Text(
                                text = if (coords != null) {
                                    String.format(Locale.US, "%.6f, %.6f", coords.first, coords.second)
                                } else {
                                    "Cari nama tempat atau letakkan pin di OpenStreetMap"
                                },
                                fontFamily = Lato,
                                fontSize = 11.sp,
                                color = if (coords != null) colorScheme.primary else colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = if (coords != null) "Ubah" else "Buka Peta",
                            fontFamily = Lato,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = colorScheme.primary
                        )
                    }
                }

                if (uiState.hasApplicablePickedAddress) {
                    val picked = uiState.lastPickedAddress!!
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colorScheme.secondaryContainer.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Alamat dari pin peta",
                                    fontFamily = Lato,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = picked.addressLine,
                                    fontFamily = Lato,
                                    fontSize = 11.sp,
                                    color = colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            TextButton(enabled = !busy, onClick = onApplyLastPickedAddress) {
                                Text("Pakai", fontFamily = Lato, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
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

                // Collapsible manual latitude / longitude controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = { showManualCoordinates = !showManualCoordinates },
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (showManualCoordinates) "Sembunyikan koordinat manual" else "Edit koordinat manual",
                            fontFamily = Lato,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.primary
                        )
                        Icon(
                            imageVector = if (showManualCoordinates) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            tint = colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    if ((uiState.latitudeRaw.isNotBlank() || uiState.longitudeRaw.isNotBlank()) && !busy) {
                        TextButton(
                            onClick = onClearCoordinates,
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "Hapus titik",
                                fontFamily = Lato,
                                fontSize = 11.sp,
                                color = colorScheme.error
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = showManualCoordinates) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            JelajahKotaTextField(
                                value = uiState.latitudeRaw,
                                onValueChange = onLatitudeChange,
                                label = "Latitude",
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
                                label = "Longitude",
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
                    }
                }
            }

            // 4. Structured Schedule, Duration & Ticket Section
            FormSectionCard(title = "Jadwal & Kunjungan") {
                // Operational Days
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Hari Operasional",
                            fontFamily = Lato,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = colorScheme.onSurface
                        )
                        Text(
                            text = uiState.formattedOperationalDays,
                            fontFamily = Lato,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        FilterChip(
                            selected = uiState.selectedDays == ScheduleDay.ALL,
                            enabled = !busy,
                            onClick = { onSelectDaysPreset(ScheduleDay.ALL) },
                            label = { Text("Setiap Hari", fontFamily = Lato, fontSize = 11.sp) }
                        )
                        FilterChip(
                            selected = uiState.selectedDays == ScheduleDay.WEEKDAYS,
                            enabled = !busy,
                            onClick = { onSelectDaysPreset(ScheduleDay.WEEKDAYS) },
                            label = { Text("Senin - Jumat", fontFamily = Lato, fontSize = 11.sp) }
                        )
                        FilterChip(
                            selected = uiState.selectedDays == ScheduleDay.WEEKEND,
                            enabled = !busy,
                            onClick = { onSelectDaysPreset(ScheduleDay.WEEKEND) },
                            label = { Text("Akhir Pekan", fontFamily = Lato, fontSize = 11.sp) }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ScheduleDay.entries.forEach { day ->
                            val selected = day in uiState.selectedDays
                            Surface(
                                onClick = { onToggleOperationalDay(day) },
                                enabled = !busy,
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) colorScheme.primary else colorScheme.surface,
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (selected) colorScheme.primary else colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = day.shortLabel,
                                        fontFamily = Lato,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = if (selected) colorScheme.onPrimary else colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                    JelajahKotaTextField(
                        value = uiState.operationalDaysNote,
                        onValueChange = onOperationalDaysNoteChange,
                        placeholder = "Catatan hari (opsional, mis. Tutup hari libur nasional)",
                        singleLine = true,
                        enabled = !busy,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                    )
                }

                HorizontalDivider(thickness = 0.5.dp, color = colorScheme.outlineVariant)

                // Opening Hours
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Buka 24 Jam",
                                fontFamily = Lato,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = colorScheme.onSurface
                            )
                            Text(
                                text = uiState.formattedOpeningHours,
                                fontFamily = Lato,
                                fontSize = 11.sp,
                                color = colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Switch(
                            checked = uiState.is24Hours,
                            enabled = !busy,
                            onCheckedChange = on24HoursChange
                        )
                    }

                    AnimatedVisibility(visible = !uiState.is24Hours) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TimePickerFieldCard(
                                label = "Jam Buka",
                                value = "${PlaceScheduleFormatter.formatTime(uiState.openHour, uiState.openMinute)} WIB",
                                enabled = !busy,
                                onClick = { activeTimePicker = ActiveTimePicker.OPEN },
                                modifier = Modifier.weight(1f)
                            )
                            TimePickerFieldCard(
                                label = "Jam Tutup",
                                value = "${PlaceScheduleFormatter.formatTime(uiState.closeHour, uiState.closeMinute)} WIB",
                                enabled = !busy,
                                onClick = { activeTimePicker = ActiveTimePicker.CLOSE },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    JelajahKotaTextField(
                        value = uiState.openingHoursNote,
                        onValueChange = onOpeningHoursNoteChange,
                        placeholder = "Catatan jam (opsional, mis. Loket 06.00 - 18.00 WIB)",
                        singleLine = true,
                        enabled = !busy,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                    )
                }

                HorizontalDivider(thickness = 0.5.dp, color = colorScheme.outlineVariant)

                // Duration Presets + Custom Minutes
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Estimasi Durasi",
                            fontFamily = Lato,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = colorScheme.onSurface
                        )
                        TextButton(
                            onClick = { showCustomDuration = !showCustomDuration },
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                        ) {
                            Text(
                                text = if (showCustomDuration) "Tutup manual" else "Atur menit",
                                fontFamily = Lato,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        PlaceScheduleFormatter.DURATION_PRESETS.forEach { preset ->
                            val selected = uiState.minDurationRaw == preset.minMinutes.toString() &&
                                uiState.maxDurationRaw == preset.maxMinutes.toString()
                            FilterChip(
                                selected = selected,
                                enabled = !busy,
                                onClick = { onApplyDurationPreset(preset.minMinutes, preset.maxMinutes) },
                                label = { Text(preset.label, fontFamily = Lato, fontSize = 11.sp) }
                            )
                        }
                    }
                    AnimatedVisibility(visible = showCustomDuration) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                JelajahKotaTextField(
                                    value = uiState.minDurationRaw,
                                    onValueChange = onMinDurationChange,
                                    label = "Min (menit)",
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
                                    label = "Maks (menit)",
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
                        }
                    }
                }

                HorizontalDivider(thickness = 0.5.dp, color = colorScheme.outlineVariant)

                // Ticket Entry Toggle + Nominal + Quick Suffix Chips
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Tiket Masuk Gratis",
                                fontFamily = Lato,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = colorScheme.onSurface
                            )
                            Text(
                                text = if (uiState.isFreeTicket) {
                                    "Ditampilkan sebagai Gratis di katalog"
                                } else {
                                    val amt = uiState.ticketPriceAmountRaw.toIntOrNull() ?: 0
                                    uiState.ticketPriceText.ifBlank {
                                        if (amt > 0) PlaceScheduleFormatter.formatTicketLabel(amt) else "Masukkan nominal tiket"
                                    }
                                },
                                fontFamily = Lato,
                                fontSize = 11.sp,
                                color = colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Switch(
                            checked = uiState.isFreeTicket,
                            enabled = !busy,
                            onCheckedChange = onFreeTicketChange
                        )
                    }

                    AnimatedVisibility(visible = !uiState.isFreeTicket) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            JelajahKotaTextField(
                                value = uiState.ticketPriceAmountRaw,
                                onValueChange = onTicketPriceAmountChange,
                                label = "Nominal Tiket (Rp)",
                                placeholder = "Contoh: 15000",
                                singleLine = true,
                                enabled = !busy,
                                isError = errors.ticketPriceError != null,
                                errorMessage = errors.ticketPriceError,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Number,
                                    imeAction = ImeAction.Next
                                )
                            )
                            val parsedAmt = uiState.ticketPriceAmountRaw.toIntOrNull() ?: 0
                            if (parsedAmt > 0) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    PlaceScheduleFormatter.TICKET_UNIT_SUFFIXES.forEach { suffix ->
                                        SuggestionChip(
                                            enabled = !busy,
                                            onClick = { onApplyTicketUnitSuffix(suffix) },
                                            label = {
                                                Text(
                                                    text = PlaceScheduleFormatter.formatTicketLabel(parsedAmt, suffix),
                                                    fontFamily = Lato,
                                                    fontSize = 11.sp
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                            JelajahKotaTextField(
                                value = uiState.ticketPriceText,
                                onValueChange = onTicketPriceTextChange,
                                label = "Label Harga (opsional)",
                                placeholder = "Contoh: Menu mulai Rp 20.000",
                                singleLine = true,
                                enabled = !busy,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done)
                            )
                        }
                    }
                }
            }

            // 5. Facilities Section
            FormSectionCard(
                title = "Fasilitas",
                trailingLabel = "${uiState.facilities.size}/${PlaceValidator.MAX_FACILITIES}"
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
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

            // 6. Publication Switches Section
            FormSectionCard(title = "Publikasi") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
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
                    modifier = Modifier.fillMaxWidth(),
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

            Spacer(modifier = Modifier.height(18.dp))
        }
    }

    val currentPicker = activeTimePicker
    if (currentPicker != null) {
        val initialHour = if (currentPicker == ActiveTimePicker.OPEN) uiState.openHour else uiState.closeHour
        val initialMinute = if (currentPicker == ActiveTimePicker.OPEN) uiState.openMinute else uiState.closeMinute
        val timeState = rememberTimePickerState(
            initialHour = initialHour,
            initialMinute = initialMinute,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { activeTimePicker = null },
            containerColor = colorScheme.surface,
            title = {
                Text(
                    text = if (currentPicker == ActiveTimePicker.OPEN) "Pilih Jam Buka" else "Pilih Jam Tutup",
                    fontFamily = JosefinSans,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TimePicker(state = timeState)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (currentPicker == ActiveTimePicker.OPEN) {
                            onOpenTimeSelected(timeState.hour, timeState.minute)
                        } else {
                            onCloseTimeSelected(timeState.hour, timeState.minute)
                        }
                        activeTimePicker = null
                    }
                ) {
                    Text("Pilih", fontFamily = Lato, fontWeight = FontWeight.Bold, color = colorScheme.primary)
                }
            },
            dismissButton = {
                TextButton(onClick = { activeTimePicker = null }) {
                    Text("Batal", fontFamily = Lato, color = colorScheme.onSurfaceVariant)
                }
            }
        )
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

@Composable
private fun FormSectionCard(
    title: String,
    subtitle: String? = null,
    trailingLabel: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        fontFamily = JosefinSans,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = colorScheme.onSurface
                    )
                    if (!trailingLabel.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = colorScheme.primaryContainer
                        ) {
                            Text(
                                text = trailingLabel,
                                fontFamily = Lato,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        fontFamily = Lato,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        color = colorScheme.onSurfaceVariant
                    )
                }
            }
            content()
        }
    }
}

@Composable
private fun EditablePlacePhotoTile(
    photo: PlaceFormPhotoItem,
    isCover: Boolean,
    canMoveLeft: Boolean,
    canMoveRight: Boolean,
    enabled: Boolean,
    onSetAsCover: () -> Unit,
    onMoveLeft: () -> Unit,
    onMoveRight: () -> Unit,
    onRemove: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = colorScheme.surfaceVariant,
        border = BorderStroke(
            width = if (isCover) 2.dp else 1.dp,
            color = if (isCover) colorScheme.primary else colorScheme.outlineVariant
        ),
        modifier = Modifier.size(width = 132.dp, height = 152.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                JelajahKotaAsyncImage(
                    imageUrl = photo.displayUri,
                    fallbackResId = R.drawable.img_destination_photo,
                    contentDescription = if (isCover) "Foto sampul utama" else "Foto galeri destinasi",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                if (isCover) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = colorScheme.primary,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp)
                    ) {
                        Text(
                            text = "Sampul",
                            fontFamily = Lato,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = colorScheme.onPrimary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.62f))
                        .clickable(enabled = enabled, role = Role.Button, onClick = onRemove),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Hapus foto",
                        tint = White,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .background(colorScheme.surface),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onMoveLeft,
                    enabled = canMoveLeft,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "Geser foto ke kiri",
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onSetAsCover,
                    enabled = enabled && !isCover,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = if (isCover) Icons.Filled.Star else Icons.Outlined.StarBorder,
                        contentDescription = if (isCover) "Sampul utama" else "Jadikan sampul utama",
                        tint = if (isCover) colorScheme.primary else colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(17.dp)
                    )
                }
                IconButton(
                    onClick = onMoveRight,
                    enabled = canMoveRight,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Geser foto ke kanan",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TimePickerFieldCard(
    label: String,
    value: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        color = colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.AccessTime,
                contentDescription = null,
                tint = colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(
                    text = label,
                    fontFamily = Lato,
                    fontSize = 10.sp,
                    color = colorScheme.onSurfaceVariant
                )
                Text(
                    text = value,
                    fontFamily = Lato,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = colorScheme.onSurface
                )
            }
        }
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
