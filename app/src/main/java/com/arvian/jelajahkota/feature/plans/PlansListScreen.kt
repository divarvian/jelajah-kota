package com.arvian.jelajahkota.feature.plans

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaAsyncImage
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaOutlinedButton
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaPrimaryButton
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaTextField
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaTopAppBar
import com.arvian.jelajahkota.core.designsystem.theme.JelajahKotaTheme
import com.arvian.jelajahkota.core.designsystem.theme.JosefinSans
import com.arvian.jelajahkota.core.designsystem.theme.Lato
import com.arvian.jelajahkota.core.domain.model.VisitPlan
import com.arvian.jelajahkota.core.domain.model.VisitPlanStatus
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
    bottomContentPadding: Dp = 0.dp,
    onNavigateToSignIn: () -> Unit = {},
    onShowMessage: (String) -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.actionMessage) {
        val msg = uiState.actionMessage
        if (msg != null) {
            viewModel.consumeActionMessage()
            onShowMessage(msg)
        }
    }

    LaunchedEffect(uiState.errorMessage) {
        val err = uiState.errorMessage
        if (err != null && uiState.dialogErrorMessage == null) {
            viewModel.clearError()
            onShowMessage(err)
        }
    }

    PlansListScreen(
        uiState = uiState,
        onPlaceClick = onNavigateToPlaceDetail,
        onSelectFilter = viewModel::selectFilter,
        onRefresh = viewModel::refresh,
        onUpdatePlan = viewModel::updatePlan,
        onDeletePlan = viewModel::deletePlan,
        onConsumeEditSuccess = viewModel::consumeEditSuccess,
        onDismissError = viewModel::clearError,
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
    bottomContentPadding: Dp = 0.dp,
    onSignInClick: () -> Unit = {},
    onSelectFilter: (PlanFilterTab) -> Unit = {},
    onRefresh: () -> Unit = {},
    onUpdatePlan: (planId: String, startEpochDay: Long, endEpochDay: Long, visitorCount: Int, notes: String) -> Unit = { _, _, _, _, _ -> },
    onConsumeEditSuccess: () -> Unit = {},
    onDismissError: () -> Unit = {}
) {
    var planPendingEdit by remember { mutableStateOf<VisitPlan?>(null) }
    var planPendingDeletion by remember { mutableStateOf<VisitPlan?>(null) }
    val colorScheme = MaterialTheme.colorScheme

    LaunchedEffect(uiState.editSuccess) {
        if (uiState.editSuccess) {
            planPendingEdit = null
            onConsumeEditSuccess()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colorScheme.background)
    ) {
        JelajahKotaTopAppBar(
            title = "Rencana Kunjungan",
            isTitleCentered = true
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp)
        ) {
            if (!uiState.isLoggedIn) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(bottom = bottomContentPadding),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 24.dp)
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
                            text = "Masuk untuk menjadwalkan tanggal kunjungan, jumlah rombongan, dan catatan perjalananmu di Kota Malang.",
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
                }
                return
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Jadwal petualangan kotamu yang telah tersimpan rapi.",
                fontFamily = Lato,
                fontWeight = FontWeight.Normal,
                fontSize = 13.sp,
                color = colorScheme.onSurfaceVariant
            )

            if (uiState.savedPlans.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilterChip(
                        selected = uiState.selectedFilter == PlanFilterTab.UPCOMING,
                        onClick = { onSelectFilter(PlanFilterTab.UPCOMING) },
                        label = {
                            Text(
                                text = "Mendatang (${uiState.upcomingPlans.size})",
                                fontFamily = Lato,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    )
                    FilterChip(
                        selected = uiState.selectedFilter == PlanFilterTab.COMPLETED,
                        onClick = { onSelectFilter(PlanFilterTab.COMPLETED) },
                        label = {
                            Text(
                                text = "Selesai (${uiState.completedPlans.size})",
                                fontFamily = Lato,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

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
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = bottomContentPadding),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(horizontal = 24.dp)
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
                                text = "Mulai jadwalkan destinasi impianmu di Kota Malang dan sekitarnya!",
                                fontFamily = Lato,
                                fontSize = 14.sp,
                                color = colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(24.dp))

                            JelajahKotaPrimaryButton(
                                text = "Jelajahi Tempat Menarik",
                                onClick = onExploreClick
                            )
                        }
                    }
                } else if (uiState.filteredPlans.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = bottomContentPadding),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(horizontal = 24.dp)
                        ) {
                            Text(
                                text = if (uiState.selectedFilter == PlanFilterTab.UPCOMING) {
                                    "Tidak ada jadwal mendatang"
                                } else {
                                    "Belum ada jadwal yang selesai"
                                },
                                fontFamily = JosefinSans,
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp,
                                color = colorScheme.onBackground,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = if (uiState.selectedFilter == PlanFilterTab.UPCOMING) {
                                    "Semua rencanamu sebelumnya ada di tab Selesai, atau buat jadwal baru sekarang."
                                } else {
                                    "Rencana yang tanggal kunjungannya sudah lewat akan tampil otomatis di sini."
                                },
                                fontFamily = Lato,
                                fontSize = 13.sp,
                                color = colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = bottomContentPadding + 16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        items(uiState.filteredPlans, key = { it.id }) { plan ->
                            PlanCardItem(
                                plan = plan,
                                status = plan.statusOn(uiState.minSelectableDate),
                                onClick = { onPlaceClick(plan.placeId) },
                                onEditClick = {
                                    onDismissError()
                                    planPendingEdit = plan
                                },
                                onDeleteClick = { planPendingDeletion = plan }
                            )
                        }
                    }
                }
            }
        }
    }

    val planToEdit = planPendingEdit
    if (planToEdit != null) {
        EditPlanDialog(
            plan = planToEdit,
            isSaving = uiState.isSaving,
            errorMessage = uiState.dialogErrorMessage,
            onDismiss = {
                if (!uiState.isSaving) {
                    onDismissError()
                    planPendingEdit = null
                }
            },
            onSave = { startEpoch, endEpoch, visitors, notes ->
                onUpdatePlan(planToEdit.id, startEpoch, endEpoch, visitors, notes)
            }
        )
    }

    val planToDelete = planPendingDeletion
    if (planToDelete != null) {
        AlertDialog(
            onDismissRequest = { planPendingDeletion = null },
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
                    text = "Yakin ingin menghapus rencana kunjungan ke ${planToDelete.placeName}?",
                    fontFamily = Lato,
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeletePlan(planToDelete.id)
                        planPendingDeletion = null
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
                TextButton(onClick = { planPendingDeletion = null }) {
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
private fun EditPlanDialog(
    plan: VisitPlan,
    isSaving: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onSave: (startEpochDay: Long, endEpochDay: Long, visitorCount: Int, notes: String) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val fallbackEpoch = LocalDate.now().toEpochDay()
    var startEpoch by remember(plan.id) {
        mutableLongStateOf(if (plan.startEpochDay > 0L) plan.startEpochDay else fallbackEpoch)
    }
    var endEpoch by remember(plan.id) {
        mutableLongStateOf(
            if (plan.endEpochDay >= startEpoch) plan.endEpochDay else startEpoch
        )
    }
    var visitorCount by remember(plan.id) {
        mutableIntStateOf(plan.visitorCount.coerceIn(VisitPlan.MIN_VISITORS, VisitPlan.MAX_VISITORS))
    }
    var notes by remember(plan.id) { mutableStateOf(plan.notes) }
    var showRangePicker by remember { mutableStateOf(false) }

    val startLocal = LocalDate.ofEpochDay(startEpoch)
    val endLocal = LocalDate.ofEpochDay(endEpoch)
    val duration = (ChronoUnit.DAYS.between(startLocal, endLocal).toInt() + 1).coerceAtLeast(1)
    val dateRangeLabel = if (startLocal == endLocal) {
        IndonesianDateFormatter.dayMonthYear(startLocal)
    } else {
        "${IndonesianDateFormatter.dayMonthYear(startLocal)} – ${IndonesianDateFormatter.dayMonthYear(endLocal)}"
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
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .border(1.dp, colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                            .clickable(enabled = !isSaving) { showRangePicker = true }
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
                                    fontWeight = FontWeight.Medium,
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
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = colorScheme.onSurface
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            enabled = !isSaving && visitorCount > VisitPlan.MIN_VISITORS,
                            onClick = { visitorCount = (visitorCount - 1).coerceAtLeast(VisitPlan.MIN_VISITORS) },
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(colorScheme.surfaceVariant)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Remove,
                                contentDescription = "Kurangi pengunjung",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = "$visitorCount org",
                            fontFamily = Lato,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )
                        IconButton(
                            enabled = !isSaving && visitorCount < VisitPlan.MAX_VISITORS,
                            onClick = { visitorCount = (visitorCount + 1).coerceAtMost(VisitPlan.MAX_VISITORS) },
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(colorScheme.surfaceVariant)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Tambah pengunjung",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                JelajahKotaTextField(
                    value = notes,
                    onValueChange = { if (it.length <= VisitPlan.MAX_NOTES_LENGTH) notes = it },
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
                        color = colorScheme.error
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
        val pickerState = rememberDateRangePickerState(
            initialSelectedStartDateMillis = startLocal.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            initialSelectedEndDateMillis = endLocal.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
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
                modifier = Modifier.height(420.dp)
            )
        }
    }
}

@Composable
private fun PlanCardItem(
    plan: VisitPlan,
    status: VisitPlanStatus,
    onClick: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val (badgeBg, badgeFg) = when (status) {
        VisitPlanStatus.UPCOMING -> colorScheme.primaryContainer to colorScheme.onPrimaryContainer
        VisitPlanStatus.ONGOING -> colorScheme.tertiaryContainer to colorScheme.onTertiaryContainer
        VisitPlanStatus.COMPLETED -> colorScheme.surface to colorScheme.onSurfaceVariant
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .border(1.dp, colorScheme.outlineVariant, RoundedCornerShape(20.dp))
            .background(colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(16.dp)
    ) {
        Column {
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
                        text = status.label,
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
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Ubah rencana",
                            tint = colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onDeleteClick,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Hapus rencana",
                            tint = colorScheme.error.copy(alpha = 0.85f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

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
                                text = "${plan.startDate} (${plan.durationDays}h)",
                                fontFamily = Lato,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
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
                                text = "${plan.visitorCount} org",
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
