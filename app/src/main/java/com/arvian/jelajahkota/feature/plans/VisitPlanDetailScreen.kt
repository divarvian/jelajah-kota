package com.arvian.jelajahkota.feature.plans

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaAsyncImage
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaOutlinedButton
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaPrimaryButton
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaTopAppBar
import com.arvian.jelajahkota.core.designsystem.theme.JosefinSans
import com.arvian.jelajahkota.core.designsystem.theme.Lato
import com.arvian.jelajahkota.core.domain.model.VisitPlan
import com.arvian.jelajahkota.core.domain.model.VisitPlanStatus
import java.time.LocalDate

@Composable
fun VisitPlanDetailRoute(
    planId: String,
    viewModel: PlansViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToPlaceDetail: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val plan = remember(planId, uiState.savedPlans) {
        uiState.savedPlans.firstOrNull { it.id == planId }
    }
    var deletedPendingNav by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(uiState.actionMessage) {
        val msg = uiState.actionMessage ?: return@LaunchedEffect
        viewModel.consumeActionMessage()
        onShowMessage(msg)
        if (deletedPendingNav) {
            deletedPendingNav = false
            onNavigateBack()
        }
    }

    LaunchedEffect(uiState.errorMessage) {
        val err = uiState.errorMessage ?: return@LaunchedEffect
        if (uiState.dialogErrorMessage == null) {
            deletedPendingNav = false
            viewModel.clearError()
            onShowMessage(err)
        }
    }

    VisitPlanDetailScreen(
        plan = plan,
        today = uiState.minSelectableDate,
        isSaving = uiState.isSaving,
        editSuccess = uiState.editSuccess,
        dialogErrorMessage = uiState.dialogErrorMessage,
        onNavigateBack = onNavigateBack,
        onOpenPlaceDetail = { plan?.placeId?.let(onNavigateToPlaceDetail) },
        onUpdateStatus = { nextStatus -> viewModel.updatePlanStatus(planId, nextStatus) },
        onUpdatePlan = { startEpoch, endEpoch, visitors, notes ->
            viewModel.updatePlan(planId, startEpoch, endEpoch, visitors, notes)
        },
        onDeletePlan = {
            deletedPendingNav = true
            viewModel.deletePlan(planId)
        },
        onConsumeEditSuccess = viewModel::consumeEditSuccess,
        onClearDialogError = viewModel::clearDialogError,
        modifier = modifier
    )
}

@Composable
fun VisitPlanDetailScreen(
    plan: VisitPlan?,
    today: LocalDate,
    isSaving: Boolean,
    editSuccess: Boolean,
    dialogErrorMessage: String?,
    onNavigateBack: () -> Unit,
    onOpenPlaceDetail: () -> Unit,
    onUpdateStatus: (VisitPlanStatus) -> Unit,
    onUpdatePlan: (startEpochDay: Long, endEpochDay: Long, visitorCount: Int, notes: String) -> Unit,
    onDeletePlan: () -> Unit,
    onConsumeEditSuccess: () -> Unit,
    onClearDialogError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    var showEditDialog by rememberSaveable { mutableStateOf(false) }
    var showDeleteDialog by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(editSuccess) {
        if (editSuccess) {
            showEditDialog = false
            onConsumeEditSuccess()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colorScheme.background)
    ) {
        JelajahKotaTopAppBar(
            title = "Detail Rencana",
            onNavigateBack = onNavigateBack
        )

        if (plan == null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "Rencana Tidak Ditemukan",
                    fontFamily = JosefinSans,
                    fontWeight = FontWeight.Bold,
                    fontSize = 19.sp,
                    color = colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Rencana kunjungan ini mungkin sudah dihapus atau belum termuat.",
                    fontFamily = Lato,
                    fontSize = 13.sp,
                    color = colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(18.dp))
                JelajahKotaOutlinedButton(
                    text = "Kembali",
                    onClick = onNavigateBack,
                    modifier = Modifier.width(180.dp)
                )
            }
            return
        }

        val isOngoingToday = plan.isOngoingOn(today)
        val isPastDue = plan.isPastDueOn(today)
        val badgeLabel = when {
            isOngoingToday -> "Sedang Berlangsung"
            else -> plan.status.label
        }
        val (badgeBg, badgeFg) = when {
            isOngoingToday -> colorScheme.tertiaryContainer to colorScheme.onTertiaryContainer
            plan.status == VisitPlanStatus.PLANNED -> colorScheme.primaryContainer to colorScheme.onPrimaryContainer
            plan.status == VisitPlanStatus.VISITED -> colorScheme.secondaryContainer to colorScheme.onSecondaryContainer
            else -> colorScheme.errorContainer to colorScheme.onErrorContainer
        }
        val dateText = if (plan.startDate == plan.endDate) {
            plan.startDate
        } else {
            "${plan.startDate} - ${plan.endDate}"
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            JelajahKotaAsyncImage(
                imageUrl = plan.imageUrl,
                fallbackResId = plan.imageResId,
                contentDescription = plan.placeName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .clip(RoundedCornerShape(22.dp))
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(shape = RoundedCornerShape(8.dp), color = badgeBg) {
                    Text(
                        text = badgeLabel,
                        fontFamily = Lato,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = badgeFg,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = plan.placeName,
                    fontFamily = JosefinSans,
                    fontWeight = FontWeight.Bold,
                    fontSize = 23.sp,
                    color = colorScheme.onBackground
                )
                if (plan.placeLocation.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = null,
                            tint = colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = plan.placeLocation,
                            fontFamily = Lato,
                            fontSize = 13.sp,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (isPastDue) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colorScheme.tertiaryContainer.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Tanggal kunjungan ini sudah lewat. Tandai sudah dikunjungi jika perjalananmu terlaksana, atau ubah tanggal ke jadwal baru.",
                        fontFamily = Lato,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = colorScheme.onSurface,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            // Summary Details Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    PlanDetailInfoRow(
                        icon = Icons.Default.CalendarMonth,
                        label = "Tanggal Kunjungan",
                        value = dateText
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 12.dp),
                        thickness = 0.5.dp,
                        color = colorScheme.outlineVariant
                    )
                    PlanDetailInfoRow(
                        icon = Icons.Rounded.Schedule,
                        label = "Durasi",
                        value = "${plan.durationDays} hari"
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 12.dp),
                        thickness = 0.5.dp,
                        color = colorScheme.outlineVariant
                    )
                    PlanDetailInfoRow(
                        icon = Icons.Default.Group,
                        label = "Jumlah Pengunjung",
                        value = "${plan.visitorCount} orang"
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 12.dp),
                        thickness = 0.5.dp,
                        color = colorScheme.outlineVariant
                    )
                    PlanDetailInfoRow(
                        icon = Icons.AutoMirrored.Rounded.Notes,
                        label = "Catatan",
                        value = plan.notes.ifBlank { "Belum ada catatan perjalanan." }
                    )
                }
            }

            // Status Actions
            Text(
                text = "Status Kunjungan",
                fontFamily = JosefinSans,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                color = colorScheme.onBackground
            )

            when (plan.status) {
                VisitPlanStatus.PLANNED -> {
                    JelajahKotaPrimaryButton(
                        text = "Tandai Dikunjungi",
                        isLoading = isSaving,
                        enabled = !isSaving,
                        leadingIcon = Icons.Default.CheckCircle,
                        onClick = { onUpdateStatus(VisitPlanStatus.VISITED) }
                    )
                    OutlinedButton(
                        onClick = { onUpdateStatus(VisitPlanStatus.CANCELLED) },
                        enabled = !isSaving,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, colorScheme.error.copy(alpha = 0.55f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colorScheme.error),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Cancel,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Batalkan Rencana",
                            fontFamily = Lato,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                }
                VisitPlanStatus.VISITED, VisitPlanStatus.CANCELLED -> {
                    JelajahKotaPrimaryButton(
                        text = "Aktifkan Kembali",
                        isLoading = isSaving,
                        enabled = !isSaving,
                        leadingIcon = Icons.Rounded.Replay,
                        onClick = { onUpdateStatus(VisitPlanStatus.PLANNED) }
                    )
                }
            }

            // Secondary Management Actions
            HorizontalDivider(thickness = 0.5.dp, color = colorScheme.outlineVariant)

            JelajahKotaOutlinedButton(
                text = "Ubah Tanggal & Catatan",
                enabled = !isSaving,
                leadingIcon = Icons.Default.Edit,
                onClick = {
                    onClearDialogError()
                    showEditDialog = true
                }
            )

            JelajahKotaOutlinedButton(
                text = "Lihat Detail Destinasi",
                enabled = !isSaving,
                onClick = onOpenPlaceDetail
            )

            TextButton(
                onClick = { showDeleteDialog = true },
                enabled = !isSaving,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = null,
                    tint = colorScheme.error,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Hapus Rencana",
                    fontFamily = Lato,
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.error
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showEditDialog && plan != null) {
        EditPlanDialog(
            plan = plan,
            minSelectableDate = today,
            isSaving = isSaving,
            errorMessage = dialogErrorMessage,
            onClearError = onClearDialogError,
            onDismiss = {
                if (!isSaving) {
                    onClearDialogError()
                    showEditDialog = false
                }
            },
            onSave = onUpdatePlan
        )
    }

    if (showDeleteDialog && plan != null) {
        AlertDialog(
            onDismissRequest = { if (!isSaving) showDeleteDialog = false },
            containerColor = colorScheme.surface,
            title = {
                Text(
                    text = "Hapus Rencana",
                    fontFamily = JosefinSans,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Yakin ingin menghapus rencana kunjungan ke ${plan.placeName}?",
                    fontFamily = Lato,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !isSaving,
                    onClick = {
                        showDeleteDialog = false
                        onDeletePlan()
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
                TextButton(enabled = !isSaving, onClick = { showDeleteDialog = false }) {
                    Text("Batal", fontFamily = Lato, color = colorScheme.onSurfaceVariant)
                }
            }
        )
    }
}

@Composable
private fun PlanDetailInfoRow(
    icon: ImageVector,
    label: String,
    value: String
) {
    val colorScheme = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.Top) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colorScheme.primary,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(19.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                fontFamily = Lato,
                fontSize = 11.sp,
                color = colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                fontFamily = Lato,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = colorScheme.onSurface
            )
        }
    }
}
