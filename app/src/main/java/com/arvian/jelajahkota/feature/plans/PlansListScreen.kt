package com.arvian.jelajahkota.feature.plans

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arvian.jelajahkota.core.common.date.IndonesianDateFormatter
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaAsyncImage
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaOutlinedButton
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaPrimaryButton
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaTab
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaTextField
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaTopAppBar
import com.arvian.jelajahkota.core.designsystem.theme.JelajahKotaTheme
import com.arvian.jelajahkota.core.designsystem.theme.JosefinSans
import com.arvian.jelajahkota.core.designsystem.theme.Lato
import com.arvian.jelajahkota.core.domain.model.Place
import com.arvian.jelajahkota.core.domain.model.VisitPlan
import com.arvian.jelajahkota.core.domain.model.VisitPlanStatus
import com.arvian.jelajahkota.navigation.AppSnackbarRequest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

@Composable
fun PlansListRoute(
    viewModel: PlansViewModel,
    onNavigateToPlaceDetail: (String) -> Unit,
    onNavigateToExplore: () -> Unit,
    modifier: Modifier = Modifier,
    onNavigateToPlanDetail: (String) -> Unit = {},
    bottomContentPadding: Dp = 0.dp,
    reselectEvents: Flow<JelajahKotaTab> = emptyFlow(),
    onNavigateToSchedulePlace: (String) -> Unit = onNavigateToPlaceDetail,
    onNavigateToSignIn: () -> Unit = {},
    onShowMessage: (String) -> Unit = {},
    onShowSnackbar: (AppSnackbarRequest) -> Unit = { onShowMessage(it.message) }
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshTodayDate()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(reselectEvents) {
        reselectEvents.collect { tab ->
            if (tab == JelajahKotaTab.JADWALKAN) {
                listState.animateScrollToItem(0)
            }
        }
    }

    LaunchedEffect(uiState.actionMessage) {
        val msg = uiState.actionMessage ?: return@LaunchedEffect
        viewModel.consumeActionMessage()
        onShowMessage(msg)
    }

    LaunchedEffect(uiState.errorMessage) {
        val err = uiState.errorMessage ?: return@LaunchedEffect
        if (uiState.dialogErrorMessage == null) {
            viewModel.clearError()
            onShowSnackbar(
                AppSnackbarRequest(
                    message = err,
                    actionLabel = "Coba Lagi",
                    onAction = viewModel::refresh
                )
            )
        }
    }

    PlansListScreen(
        uiState = uiState,
        listState = listState,
        onPlaceClick = onNavigateToPlaceDetail,
        onPlanDetailClick = onNavigateToPlanDetail,
        onSchedulePlaceClick = onNavigateToSchedulePlace,
        onSelectFilter = viewModel::selectFilter,
        onRefresh = viewModel::refresh,
        onUpdatePlan = viewModel::updatePlan,
        onDeletePlan = viewModel::deletePlan,
        onConsumeEditSuccess = viewModel::consumeEditSuccess,
        onDismissError = viewModel::clearError,
        onClearDialogError = viewModel::clearDialogError,
        onExploreClick = onNavigateToExplore,
        onSignInClick = onNavigateToSignIn,
        bottomContentPadding = bottomContentPadding,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlansListScreen(
    uiState: PlansUiState,
    onPlaceClick: (String) -> Unit,
    onDeletePlan: (String) -> Unit,
    onExploreClick: () -> Unit,
    modifier: Modifier = Modifier,
    onPlanDetailClick: ((String) -> Unit)? = null,
    listState: LazyListState = rememberLazyListState(),
    bottomContentPadding: Dp = 0.dp,
    onSchedulePlaceClick: (String) -> Unit = onPlaceClick,
    onSignInClick: () -> Unit = {},
    onSelectFilter: (PlanFilterTab) -> Unit = {},
    onRefresh: () -> Unit = {},
    onUpdatePlan: (planId: String, startEpochDay: Long, endEpochDay: Long, visitorCount: Int, notes: String) -> Unit = { _, _, _, _, _ -> },
    onConsumeEditSuccess: () -> Unit = {},
    onDismissError: () -> Unit = {},
    onClearDialogError: () -> Unit = {}
) {
    var planPendingEditId by rememberSaveable { mutableStateOf<String?>(null) }
    var planPendingDeletionId by rememberSaveable { mutableStateOf<String?>(null) }
    var showPickPlaceSheet by rememberSaveable { mutableStateOf(false) }
    val colorScheme = MaterialTheme.colorScheme

    val planPendingEdit = remember(planPendingEditId, uiState.savedPlans) {
        planPendingEditId?.let { id -> uiState.savedPlans.firstOrNull { it.id == id } }
    }
    val planPendingDeletion = remember(planPendingDeletionId, uiState.savedPlans) {
        planPendingDeletionId?.let { id -> uiState.savedPlans.firstOrNull { it.id == id } }
    }

    LaunchedEffect(uiState.editSuccess) {
        if (uiState.editSuccess) {
            planPendingEditId = null
            onConsumeEditSuccess()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colorScheme.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            val plansSubtitle = when {
                !uiState.isLoggedIn || uiState.savedPlans.isEmpty() -> null
                uiState.plannedPlans.isNotEmpty() -> "${uiState.plannedPlans.size} jadwal direncanakan"
                else -> "${uiState.savedPlans.size} jadwal tersimpan"
            }

            JelajahKotaTopAppBar(
                title = "Rencana Kunjungan",
                subtitle = plansSubtitle,
                isTitleCentered = true
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp)
            ) {
                if (!uiState.isLoggedIn) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = bottomContentPadding + 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .clip(CircleShape)
                                .background(colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.CalendarMonth,
                                contentDescription = null,
                                tint = colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Atur Rencana Kunjunganmu",
                            fontFamily = JosefinSans,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = colorScheme.onBackground,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Masuk untuk menjadwalkan tanggal kunjungan, jumlah pengunjung, dan catatan perjalananmu.",
                            fontFamily = Lato,
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(22.dp))
                        JelajahKotaPrimaryButton(
                            text = "Masuk / Daftar",
                            onClick = onSignInClick
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        JelajahKotaOutlinedButton(
                            text = "Jelajahi Destinasi",
                            onClick = onExploreClick
                        )
                    }
                    return
                }

                if (uiState.savedPlans.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = uiState.selectedFilter == PlanFilterTab.PLANNED,
                            onClick = { onSelectFilter(PlanFilterTab.PLANNED) },
                            label = {
                                Text(
                                    text = "Direncanakan (${uiState.plannedPlans.size})",
                                    fontFamily = Lato,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        )
                        FilterChip(
                            selected = uiState.selectedFilter == PlanFilterTab.VISITED,
                            onClick = { onSelectFilter(PlanFilterTab.VISITED) },
                            label = {
                                Text(
                                    text = "Dikunjungi (${uiState.visitedPlans.size})",
                                    fontFamily = Lato,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        )
                        FilterChip(
                            selected = uiState.selectedFilter == PlanFilterTab.CANCELLED,
                            onClick = { onSelectFilter(PlanFilterTab.CANCELLED) },
                            label = {
                                Text(
                                    text = "Dibatalkan (${uiState.cancelledPlans.size})",
                                    fontFamily = Lato,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                PullToRefreshBox(
                    isRefreshing = uiState.isRefreshing,
                    onRefresh = onRefresh,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    if (uiState.isLoading) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = colorScheme.primary)
                        }
                    } else if (uiState.savedPlans.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(
                                    start = 24.dp,
                                    end = 24.dp,
                                    top = 24.dp,
                                    bottom = bottomContentPadding + 88.dp
                                ),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(80.dp)
                                    .clip(CircleShape)
                                    .background(colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CalendarMonth,
                                    contentDescription = null,
                                    tint = colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(40.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            Text(
                                text = "Belum Ada Rencana Kunjungan",
                                fontFamily = JosefinSans,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp,
                                color = colorScheme.onBackground,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            Text(
                                text = "Jadwalkan destinasi favoritmu agar perjalanan lebih terencana.",
                                fontFamily = Lato,
                                fontSize = 14.sp,
                                color = colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(22.dp))

                            JelajahKotaPrimaryButton(
                                text = "Buat Rencana Baru",
                                onClick = {
                                    if (uiState.availablePlaces.isNotEmpty()) {
                                        showPickPlaceSheet = true
                                    } else {
                                        onExploreClick()
                                    }
                                }
                            )
                        }
                    } else if (uiState.filteredPlans.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(
                                    start = 24.dp,
                                    end = 24.dp,
                                    top = 24.dp,
                                    bottom = bottomContentPadding + 88.dp
                                ),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            val (emptyTitle, emptyDesc) = when (uiState.selectedFilter) {
                                PlanFilterTab.PLANNED ->
                                    "Tidak ada jadwal direncanakan" to
                                        "Buat rencana kunjungan baru atau aktifkan kembali jadwal yang dibatalkan."
                                PlanFilterTab.VISITED ->
                                    "Belum ada destinasi yang dikunjungi" to
                                        "Buka detail rencana untuk menandai kunjungan yang sudah selesai."
                                PlanFilterTab.CANCELLED ->
                                    "Tidak ada rencana yang dibatalkan" to
                                        "Rencana yang kamu batalkan akan tercatat rapi di sini."
                            }
                            Text(
                                text = emptyTitle,
                                fontFamily = JosefinSans,
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp,
                                color = colorScheme.onBackground,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = emptyDesc,
                                fontFamily = Lato,
                                fontSize = 13.sp,
                                color = colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            if (uiState.selectedFilter == PlanFilterTab.PLANNED) {
                                Spacer(modifier = Modifier.height(18.dp))
                                JelajahKotaPrimaryButton(
                                    text = "Buat Rencana Baru",
                                    onClick = {
                                        if (uiState.availablePlaces.isNotEmpty()) {
                                            showPickPlaceSheet = true
                                        } else {
                                            onExploreClick()
                                        }
                                    },
                                    modifier = Modifier.width(210.dp)
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = bottomContentPadding + 88.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            items(uiState.filteredPlans, key = { it.id }) { plan ->
                                PlanCardItem(
                                    plan = plan,
                                    today = uiState.minSelectableDate,
                                    onClick = {
                                        if (onPlanDetailClick != null) {
                                            onPlanDetailClick(plan.id)
                                        } else {
                                            onPlaceClick(plan.placeId)
                                        }
                                    },
                                    onEditClick = {
                                        onDismissError()
                                        planPendingEditId = plan.id
                                    },
                                    onDeleteClick = { planPendingDeletionId = plan.id }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Quick Create Plan FAB (+)
        if (uiState.isLoggedIn) {
            FloatingActionButton(
                onClick = {
                    if (uiState.availablePlaces.isNotEmpty()) {
                        showPickPlaceSheet = true
                    } else {
                        onExploreClick()
                    }
                },
                containerColor = colorScheme.primary,
                contentColor = colorScheme.onPrimary,
                shape = CircleShape,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 20.dp, bottom = bottomContentPadding + 16.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Buat rencana kunjungan baru"
                )
            }
        }
    }

    if (showPickPlaceSheet) {
        PickDestinationBottomSheet(
            places = uiState.availablePlaces,
            onDismiss = { showPickPlaceSheet = false },
            onSelectPlace = { place ->
                showPickPlaceSheet = false
                onSchedulePlaceClick(place.id)
            }
        )
    }

    if (planPendingEdit != null) {
        EditPlanDialog(
            plan = planPendingEdit,
            minSelectableDate = uiState.minSelectableDate,
            isSaving = uiState.isSaving,
            errorMessage = uiState.dialogErrorMessage,
            onClearError = onClearDialogError,
            onDismiss = {
                if (!uiState.isSaving) {
                    onDismissError()
                    planPendingEditId = null
                }
            },
            onSave = { startEpoch, endEpoch, visitors, notes ->
                onUpdatePlan(planPendingEdit.id, startEpoch, endEpoch, visitors, notes)
            }
        )
    }

    if (planPendingDeletion != null) {
        AlertDialog(
            onDismissRequest = { planPendingDeletionId = null },
            containerColor = colorScheme.surface,
            titleContentColor = colorScheme.onSurface,
            textContentColor = colorScheme.onSurfaceVariant,
            title = {
                Text(
                    text = "Hapus Rencana Kunjungan",
                    fontFamily = JosefinSans,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Yakin ingin menghapus rencana kunjungan ke ${planPendingDeletion.placeName}?",
                    fontFamily = Lato,
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeletePlan(planPendingDeletion.id)
                        planPendingDeletionId = null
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
                TextButton(onClick = { planPendingDeletionId = null }) {
                    Text(
                        text = "Batal",
                        fontFamily = Lato,
                        color = colorScheme.onSurface
                    )
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PickDestinationBottomSheet(
    places: List<Place>,
    onDismiss: () -> Unit,
    onSelectPlace: (Place) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val focusManager = LocalFocusManager.current
    var query by rememberSaveable { mutableStateOf("") }

    val filtered = remember(places, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) {
            places
        } else {
            places.filter {
                it.name.lowercase().contains(q) ||
                    it.city.lowercase().contains(q) ||
                    it.category.lowercase().contains(q)
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
        ) {
            Text(
                text = "Pilih Destinasi Kunjungan",
                fontFamily = JosefinSans,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Pilih destinasi terlebih dahulu, lalu tentukan tanggal kunjunganmu.",
                fontFamily = Lato,
                fontSize = 12.sp,
                color = colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(14.dp))

            JelajahKotaTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = "Cari nama destinasi atau kota...",
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                leadingIcon = {
                    Icon(imageVector = Icons.Default.Search, contentDescription = null)
                },
                trailingIcon = if (query.isNotEmpty()) {
                    {
                        IconButton(
                            onClick = { query = "" },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Clear,
                                contentDescription = "Hapus pencarian",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                } else {
                    null
                }
            )

            Spacer(modifier = Modifier.height(12.dp))

            if (filtered.isEmpty()) {
                Text(
                    text = "Tidak ada destinasi yang cocok dengan \"$query\".",
                    fontFamily = Lato,
                    fontSize = 13.sp,
                    color = colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.id }) { place ->
                        Surface(
                            onClick = { onSelectPlace(place) },
                            shape = RoundedCornerShape(14.dp),
                            color = colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                JelajahKotaAsyncImage(
                                    imageUrl = place.imageUrl,
                                    fallbackResId = place.imageResId,
                                    contentDescription = place.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = place.name,
                                        fontFamily = JosefinSans,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = listOf(place.category, place.city)
                                            .filter { it.isNotBlank() }
                                            .joinToString(", "),
                                        fontFamily = Lato,
                                        fontSize = 12.sp,
                                        color = colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EditPlanDialog(
    plan: VisitPlan,
    minSelectableDate: LocalDate,
    isSaving: Boolean,
    errorMessage: String?,
    onClearError: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (startEpochDay: Long, endEpochDay: Long, visitorCount: Int, notes: String) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val fallbackEpoch = minSelectableDate.toEpochDay()
    var startEpoch by rememberSaveable(plan.id) {
        mutableLongStateOf(if (plan.startEpochDay > 0L) plan.startEpochDay else fallbackEpoch)
    }
    var endEpoch by rememberSaveable(plan.id) {
        mutableLongStateOf(
            if (plan.endEpochDay >= startEpoch) plan.endEpochDay else startEpoch
        )
    }
    var visitorCount by rememberSaveable(plan.id) {
        mutableIntStateOf(plan.visitorCount.coerceIn(VisitPlan.MIN_VISITORS, VisitPlan.MAX_VISITORS))
    }
    var notes by rememberSaveable(plan.id) { mutableStateOf(plan.notes) }
    var showRangePicker by remember { mutableStateOf(false) }

    val startLocal = LocalDate.ofEpochDay(startEpoch)
    val endLocal = LocalDate.ofEpochDay(endEpoch)
    val duration = (ChronoUnit.DAYS.between(startLocal, endLocal).toInt() + 1).coerceAtLeast(1)
    val dateRangeLabel = if (startLocal == endLocal) {
        IndonesianDateFormatter.dayMonthYear(startLocal)
    } else {
        "${IndonesianDateFormatter.dayMonthYear(startLocal)} - ${IndonesianDateFormatter.dayMonthYear(endLocal)}"
    }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        containerColor = colorScheme.surface,
        titleContentColor = colorScheme.onSurface,
        title = {
            Column {
                Text(
                    text = "Ubah Rencana",
                    fontFamily = JosefinSans,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = plan.placeName,
                    fontFamily = Lato,
                    fontSize = 12.sp,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Column {
                    Text(
                        text = "Tanggal Kunjungan",
                        fontFamily = Lato,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        onClick = { showRangePicker = true },
                        enabled = !isSaving,
                        shape = RoundedCornerShape(14.dp),
                        color = colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(
                                    imageVector = Icons.Default.CalendarMonth,
                                    contentDescription = null,
                                    tint = colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "$dateRangeLabel ($duration hari)",
                                    fontFamily = Lato,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Normal,
                                    color = colorScheme.onSurface
                                )
                            }
                            Text(
                                text = "Ubah",
                                fontFamily = Lato,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = colorScheme.primary
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Jumlah Pengunjung",
                        fontFamily = Lato,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = colorScheme.onSurface
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            enabled = !isSaving && visitorCount > VisitPlan.MIN_VISITORS,
                            onClick = {
                                visitorCount = (visitorCount - 1).coerceAtLeast(VisitPlan.MIN_VISITORS)
                                onClearError()
                            },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Remove,
                                    contentDescription = "Kurangi pengunjung",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Text(
                            text = "$visitorCount orang",
                            fontFamily = Lato,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                        IconButton(
                            enabled = !isSaving && visitorCount < VisitPlan.MAX_VISITORS,
                            onClick = {
                                visitorCount = (visitorCount + 1).coerceAtMost(VisitPlan.MAX_VISITORS)
                                onClearError()
                            },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "Tambah pengunjung",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                JelajahKotaTextField(
                    value = notes,
                    onValueChange = {
                        if (it.length <= VisitPlan.MAX_NOTES_LENGTH) {
                            notes = it
                            onClearError()
                        }
                    },
                    label = "Catatan Perjalanan",
                    placeholder = "Tulis perlengkapan atau agenda khusus...",
                    singleLine = false,
                    enabled = !isSaving,
                    supportingText = "${notes.length}/${VisitPlan.MAX_NOTES_LENGTH}"
                )

                if (!errorMessage.isNullOrBlank()) {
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
                onClick = { onSave(startEpoch, endEpoch, visitorCount, notes) }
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
                    text = if (isSaving) "Menyimpan..." else "Simpan",
                    fontFamily = Lato,
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.primary
                )
            }
        },
        dismissButton = {
            TextButton(enabled = !isSaving, onClick = onDismiss) {
                Text(
                    text = "Batal",
                    fontFamily = Lato,
                    color = colorScheme.onSurfaceVariant
                )
            }
        }
    )

    if (showRangePicker) {
        val minUtcMillis = minSelectableDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val initialPickerStart = if (startLocal.isBefore(minSelectableDate)) minSelectableDate else startLocal
        val initialPickerEnd = if (endLocal.isBefore(initialPickerStart)) initialPickerStart else endLocal

        val pickerState = rememberDateRangePickerState(
            initialSelectedStartDateMillis = initialPickerStart.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            initialSelectedEndDateMillis = initialPickerEnd.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis >= minUtcMillis
                override fun isSelectableYear(year: Int): Boolean = year >= minSelectableDate.year
            }
        )
        DatePickerDialog(
            onDismissRequest = { showRangePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val sMillis = pickerState.selectedStartDateMillis
                        val eMillis = pickerState.selectedEndDateMillis ?: sMillis
                        if (sMillis != null && eMillis != null) {
                            val sDate = Instant.ofEpochMilli(sMillis).atZone(ZoneOffset.UTC).toLocalDate()
                            val eDate = Instant.ofEpochMilli(eMillis).atZone(ZoneOffset.UTC).toLocalDate()
                            startEpoch = sDate.toEpochDay()
                            endEpoch = maxOf(sDate.toEpochDay(), eDate.toEpochDay())
                            onClearError()
                        }
                        showRangePicker = false
                    }
                ) {
                    Text("Pilih", fontFamily = Lato, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRangePicker = false }) {
                    Text("Batal", fontFamily = Lato)
                }
            }
        ) {
            DateRangePicker(
                state = pickerState,
                modifier = Modifier.weight(1f, fill = false)
            )
        }
    }
}

@Composable
private fun PlanCardItem(
    plan: VisitPlan,
    today: LocalDate,
    onClick: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val isOngoingToday = plan.isOngoingOn(today)
    val badgeLabel = if (isOngoingToday) "Hari Ini" else plan.status.label
    val (badgeBg, badgeFg) = when {
        isOngoingToday -> colorScheme.tertiaryContainer to colorScheme.onTertiaryContainer
        plan.status == VisitPlanStatus.PLANNED -> colorScheme.primaryContainer to colorScheme.onPrimaryContainer
        plan.status == VisitPlanStatus.VISITED -> colorScheme.secondaryContainer to colorScheme.onSecondaryContainer
        else -> colorScheme.errorContainer to colorScheme.onErrorContainer
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = badgeBg
                ) {
                    Text(
                        text = badgeLabel,
                        fontFamily = Lato,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = badgeFg,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onEditClick,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Ubah rencana",
                            tint = colorScheme.primary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(2.dp))
                    IconButton(
                        onClick = onDeleteClick,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Hapus rencana",
                            tint = colorScheme.error.copy(alpha = 0.88f),
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                JelajahKotaAsyncImage(
                    imageUrl = plan.imageUrl,
                    fallbackResId = plan.imageResId,
                    contentDescription = plan.placeName,
                    modifier = Modifier
                        .size(80.dp)
                        .clip(RoundedCornerShape(16.dp)),
                    contentScale = ContentScale.Crop
                )

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = plan.placeName,
                        fontFamily = JosefinSans,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        color = colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = null,
                            tint = colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = plan.placeLocation.ifBlank { "Kota Malang" },
                            fontFamily = Lato,
                            fontSize = 12.sp,
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CalendarMonth,
                                contentDescription = null,
                                tint = colorScheme.primary,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${plan.startDate} (${plan.durationDays} hari)",
                                fontFamily = Lato,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Group,
                                contentDescription = null,
                                tint = colorScheme.onSurface,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${plan.visitorCount} orang",
                                fontFamily = Lato,
                                fontSize = 11.sp,
                                color = colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            if (plan.notes.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Catatan: ${plan.notes}",
                    fontFamily = Lato,
                    fontSize = 12.sp,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun PlansListScreenPreview() {
    JelajahKotaTheme {
        PlansListScreen(
            uiState = PlansUiState(),
            onPlaceClick = {},
            onDeletePlan = {},
            onExploreClick = {}
        )
    }
}
