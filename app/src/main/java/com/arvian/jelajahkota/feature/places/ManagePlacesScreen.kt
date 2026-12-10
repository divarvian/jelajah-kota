package com.arvian.jelajahkota.feature.places

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaAsyncImage
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaPrimaryButton
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaTopAppBar
import com.arvian.jelajahkota.core.designsystem.theme.JosefinSans
import com.arvian.jelajahkota.core.designsystem.theme.Lato
import com.arvian.jelajahkota.core.domain.model.Place
import com.arvian.jelajahkota.navigation.AppSnackbarRequest

@Composable
fun ManagePlacesRoute(
    viewModel: ManagePlacesViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToPlaceDetail: (String) -> Unit,
    onNavigateToCreatePlace: () -> Unit,
    onNavigateToEditPlace: (String) -> Unit,
    modifier: Modifier = Modifier,
    onShowMessage: (String) -> Unit = {},
    onShowSnackbar: (AppSnackbarRequest) -> Unit = { onShowMessage(it.message) }
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.actionMessage) {
        val msg = uiState.actionMessage ?: return@LaunchedEffect
        viewModel.consumeActionMessage()
        onShowMessage(msg)
    }

    LaunchedEffect(uiState.errorMessage) {
        val error = uiState.errorMessage ?: return@LaunchedEffect
        viewModel.consumeErrorMessage()
        onShowSnackbar(
            AppSnackbarRequest(
                message = error,
                actionLabel = "Coba Lagi",
                onAction = viewModel::refresh
            )
        )
    }

    ManagePlacesScreen(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onSearchQueryChange = viewModel::onSearchQueryChange,
        onSelectFilter = viewModel::onSelectFilter,
        onRefresh = viewModel::refresh,
        onAddPlaceClick = onNavigateToCreatePlace,
        onPlaceClick = onNavigateToPlaceDetail,
        onEditPlaceClick = onNavigateToEditPlace,
        onTogglePublished = { place -> viewModel.setPublished(place, !place.isPublished) },
        onConfirmDelete = viewModel::deletePlace,
        onConfirmArchiveInstead = { place -> viewModel.setPublished(place, false) },
        onDismissArchivePrompt = viewModel::dismissArchivePrompt,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManagePlacesScreen(
    uiState: ManagePlacesUiState,
    onNavigateBack: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectFilter: (ManagePlaceFilter) -> Unit,
    onRefresh: () -> Unit,
    onAddPlaceClick: () -> Unit,
    onPlaceClick: (String) -> Unit,
    onEditPlaceClick: (String) -> Unit,
    onTogglePublished: (Place) -> Unit,
    onConfirmDelete: (Place) -> Unit,
    onConfirmArchiveInstead: (Place) -> Unit,
    onDismissArchivePrompt: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    var pendingDeleteId by rememberSaveable { mutableStateOf<String?>(null) }
    val pendingDeletePlace = remember(pendingDeleteId, uiState.places) {
        pendingDeleteId?.let { id -> uiState.places.firstOrNull { it.id == id } }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colorScheme.background)
    ) {
        val subtitle = if (uiState.isAdmin && uiState.places.isNotEmpty()) {
            "${uiState.publishedCount} aktif, ${uiState.draftCount} draft"
        } else {
            null
        }
        JelajahKotaTopAppBar(
            title = "Kelola Katalog",
            subtitle = subtitle,
            onNavigateBack = onNavigateBack,
            actions = {
                if (uiState.isAdmin) {
                    IconButton(
                        onClick = onAddPlaceClick,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Tambah tempat baru",
                                tint = colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        )

        if (!uiState.isAdmin) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(32.dp)
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Khusus Administrator",
                    fontFamily = JosefinSans,
                    fontWeight = FontWeight.Bold,
                    fontSize = 19.sp,
                    color = colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Akunmu tidak memiliki hak pengelolaan katalog destinasi.",
                    fontFamily = Lato,
                    fontSize = 13.sp,
                    color = colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
            return
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (uiState.searchQuery.isEmpty()) {
                            Text(
                                text = "Cari nama tempat, kota, atau kategori...",
                                fontFamily = Lato,
                                fontSize = 13.sp,
                                color = colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = uiState.searchQuery,
                            onValueChange = onSearchQueryChange,
                            singleLine = true,
                            textStyle = TextStyle(
                                fontFamily = Lato,
                                fontSize = 13.sp,
                                color = colorScheme.onSurface
                            ),
                            cursorBrush = SolidColor(colorScheme.primary),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (uiState.searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { onSearchQueryChange("") },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Clear,
                                contentDescription = "Hapus pencarian",
                                tint = colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ManagePlaceFilter.entries.forEach { filter ->
                    val count = when (filter) {
                        ManagePlaceFilter.ALL -> uiState.places.size
                        ManagePlaceFilter.PUBLISHED -> uiState.publishedCount
                        ManagePlaceFilter.DRAFT -> uiState.draftCount
                    }
                    FilterChip(
                        selected = uiState.selectedFilter == filter,
                        onClick = { onSelectFilter(filter) },
                        label = {
                            Text(
                                text = "${filter.label} ($count)",
                                fontFamily = Lato,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    )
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
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = colorScheme.primary)
                }
            } else if (uiState.filteredPlaces.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = if (uiState.places.isEmpty()) "Katalog Masih Kosong" else "Tidak Ada Tempat yang Cocok",
                        fontFamily = JosefinSans,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (uiState.places.isEmpty()) {
                            "Tambahkan destinasi pertama agar tampil di direktori pengguna."
                        } else {
                            "Coba ubah kata kunci pencarian atau pilih filter status lain."
                        },
                        fontFamily = Lato,
                        fontSize = 13.sp,
                        color = colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    if (uiState.places.isEmpty()) {
                        Spacer(modifier = Modifier.height(16.dp))
                        JelajahKotaPrimaryButton(
                            text = "Tambah Tempat",
                            onClick = onAddPlaceClick,
                            modifier = Modifier.width(190.dp)
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding(),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(uiState.filteredPlaces, key = { it.id }) { place ->
                        ManagePlaceRowCard(
                            place = place,
                            isBusy = uiState.busyPlaceId == place.id,
                            onClick = { onPlaceClick(place.id) },
                            onEditClick = { onEditPlaceClick(place.id) },
                            onTogglePublished = { onTogglePublished(place) },
                            onDeleteClick = { pendingDeleteId = place.id }
                        )
                    }
                }
            }
        }
    }

    if (pendingDeletePlace != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteId = null },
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
                    text = "Yakin ingin menghapus ${pendingDeletePlace.name} secara permanen? Jika sudah memiliki ulasan, rencana kunjungan, atau foto pengunjung, kamu bisa menonaktifkan publikasinya.",
                    fontFamily = Lato,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val target = pendingDeletePlace
                        pendingDeleteId = null
                        onConfirmDelete(target)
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
                TextButton(onClick = { pendingDeleteId = null }) {
                    Text("Batal", fontFamily = Lato, color = colorScheme.onSurfaceVariant)
                }
            }
        )
    }

    val archiveTarget = uiState.pendingArchivePlace
    if (archiveTarget != null) {
        AlertDialog(
            onDismissRequest = onDismissArchivePrompt,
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
                    text = "${archiveTarget.name} masih memiliki data terkait dari pengguna (ulasan, rencana kunjungan, atau foto). Nonaktifkan publikasi agar tempat ini disembunyikan dari katalog publik tanpa menghapus riwayat pengguna.",
                    fontFamily = Lato,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
            },
            confirmButton = {
                TextButton(onClick = { onConfirmArchiveInstead(archiveTarget) }) {
                    Text(
                        text = "Nonaktifkan Publikasi",
                        fontFamily = Lato,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.primary
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissArchivePrompt) {
                    Text("Tutup", fontFamily = Lato, color = colorScheme.onSurfaceVariant)
                }
            }
        )
    }
}

@Composable
private fun ManagePlaceRowCard(
    place: Place,
    isBusy: Boolean,
    onClick: () -> Unit,
    onEditClick: () -> Unit,
    onTogglePublished: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val statusBg = if (place.isPublished) colorScheme.primaryContainer else colorScheme.surfaceVariant
    val statusFg = if (place.isPublished) colorScheme.onPrimaryContainer else colorScheme.onSurfaceVariant

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            JelajahKotaAsyncImage(
                imageUrl = place.imageUrl,
                fallbackResId = place.imageResId,
                contentDescription = place.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(68.dp)
                    .clip(RoundedCornerShape(12.dp))
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(shape = RoundedCornerShape(6.dp), color = statusBg) {
                        Text(
                            text = if (place.isPublished) "Aktif" else "Draft",
                            fontFamily = Lato,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = statusFg,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = place.category,
                        fontFamily = Lato,
                        fontSize = 11.sp,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = place.name,
                    fontFamily = Lato,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val areaLabel = listOf(place.district, place.city).filter { it.isNotBlank() }.joinToString(", ")
                Text(
                    text = areaLabel,
                    fontFamily = Lato,
                    fontSize = 12.sp,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (isBusy) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .padding(horizontal = 10.dp)
                        .size(20.dp),
                    strokeWidth = 2.dp,
                    color = colorScheme.primary
                )
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onTogglePublished, modifier = Modifier.size(40.dp)) {
                        Icon(
                            imageVector = if (place.isPublished) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (place.isPublished) "Simpan sebagai draft" else "Publikasikan",
                            tint = colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(onClick = onEditClick, modifier = Modifier.size(40.dp)) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Ubah tempat",
                            tint = colorScheme.primary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(onClick = onDeleteClick, modifier = Modifier.size(40.dp)) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Hapus tempat",
                            tint = colorScheme.error,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }
    }
}
