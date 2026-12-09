package com.arvian.jelajahkota.feature.favorites

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arvian.jelajahkota.R
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaAsyncImage
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaOutlinedButton
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaPrimaryButton
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaTab
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaTextField
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaTopAppBar
import com.arvian.jelajahkota.core.designsystem.component.formatRating
import com.arvian.jelajahkota.core.designsystem.theme.HeartRed
import com.arvian.jelajahkota.core.designsystem.theme.JelajahKotaTheme
import com.arvian.jelajahkota.core.designsystem.theme.JosefinSans
import com.arvian.jelajahkota.core.designsystem.theme.Lato
import com.arvian.jelajahkota.core.designsystem.theme.starAccentColor
import com.arvian.jelajahkota.core.domain.model.Place
import com.arvian.jelajahkota.navigation.AppSnackbarRequest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

@Composable
fun FavoritesRoute(
    viewModel: FavoritesViewModel,
    modifier: Modifier = Modifier,
    bottomContentPadding: Dp = 0.dp,
    reselectEvents: Flow<JelajahKotaTab> = emptyFlow(),
    onNavigateToPlaceDetail: (String) -> Unit = {},
    onNavigateToExplore: () -> Unit = {},
    onNavigateToSignIn: () -> Unit = {},
    onShowMessage: (String) -> Unit = {},
    onShowSnackbar: (AppSnackbarRequest) -> Unit = { onShowMessage(it.message) }
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val gridState = rememberLazyGridState()

    LaunchedEffect(reselectEvents) {
        reselectEvents.collect { tab ->
            if (tab == JelajahKotaTab.FAVORIT) {
                gridState.animateScrollToItem(0)
            }
        }
    }

    LaunchedEffect(uiState.recentlyRemovedPlace) {
        val removed = uiState.recentlyRemovedPlace ?: return@LaunchedEffect
        viewModel.consumeRecentlyRemoved()
        onShowSnackbar(
            AppSnackbarRequest(
                message = "${removed.name} dihapus dari favorit.",
                actionLabel = "Urungkan",
                onAction = { viewModel.restoreFavorite(removed.id) }
            )
        )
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

    FavoritesScreen(
        uiState = uiState,
        gridState = gridState,
        onSearchQueryChange = viewModel::onSearchQueryChange,
        onToggleFavorite = viewModel::toggleFavorite,
        onPlaceClick = onNavigateToPlaceDetail,
        onRefresh = viewModel::refresh,
        onExploreClick = onNavigateToExplore,
        onSignInClick = onNavigateToSignIn,
        bottomContentPadding = bottomContentPadding,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoritesScreen(
    uiState: FavoritesUiState,
    onSearchQueryChange: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onPlaceClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    gridState: LazyGridState = rememberLazyGridState(),
    bottomContentPadding: Dp = 0.dp,
    onRefresh: () -> Unit = {},
    onExploreClick: () -> Unit = {},
    onSignInClick: () -> Unit = {}
) {
    val colorScheme = MaterialTheme.colorScheme
    val focusManager = LocalFocusManager.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colorScheme.background)
            .imePadding()
    ) {
        val favoritesSubtitle = if (uiState.isLoggedIn && uiState.favoritePlaces.isNotEmpty()) {
            "${uiState.favoritePlaces.size} destinasi tersimpan"
        } else {
            null
        }

        JelajahKotaTopAppBar(
            title = "Tempat Favorit",
            subtitle = favoritesSubtitle,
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
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Favorite,
                            contentDescription = null,
                            tint = colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Simpan Destinasi Favoritmu",
                        fontFamily = JosefinSans,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        color = colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Masuk untuk menyimpan destinasi favorit dan mengaksesnya kapan saja.",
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

            if (uiState.favoritePlaces.isNotEmpty() || uiState.searchQuery.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))

                JelajahKotaTextField(
                    value = uiState.searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = "Cari nama, kategori, atau kota...",
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = { focusManager.clearFocus() }
                    ),
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null
                        )
                    },
                    trailingIcon = if (uiState.searchQuery.isNotEmpty()) {
                        {
                            IconButton(
                                onClick = { onSearchQueryChange("") },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = "Hapus pencarian favorit",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    } else {
                        null
                    }
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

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
                } else if (uiState.filteredPlaces.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(
                                start = 24.dp,
                                end = 24.dp,
                                top = 24.dp,
                                bottom = bottomContentPadding + 24.dp
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Favorite,
                                contentDescription = null,
                                tint = colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.size(32.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Text(
                            text = if (uiState.searchQuery.isNotBlank()) "Tidak Ditemukan" else "Belum Ada Favorit",
                            fontFamily = JosefinSans,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = colorScheme.onBackground,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = if (uiState.searchQuery.isNotBlank()) {
                                "Tidak ada tempat favorit yang sesuai dengan kata kunci \"${uiState.searchQuery}\"."
                            } else {
                                "Jelajahi berbagai destinasi menarik dan ketuk tombol hati untuk menyimpannya di sini."
                            },
                            fontFamily = Lato,
                            fontSize = 13.sp,
                            color = colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(20.dp))

                        if (uiState.searchQuery.isNotBlank()) {
                            JelajahKotaOutlinedButton(
                                text = "Hapus Pencarian",
                                onClick = { onSearchQueryChange("") },
                                modifier = Modifier.width(190.dp)
                            )
                        } else {
                            JelajahKotaPrimaryButton(
                                text = "Mulai Jelajahi",
                                onClick = onExploreClick,
                                modifier = Modifier.width(190.dp)
                            )
                        }
                    }
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        if (uiState.searchQuery.isNotBlank()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Hasil Pencarian",
                                    fontFamily = Lato,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = colorScheme.onBackground
                                )
                                Text(
                                    text = "${uiState.filteredPlaces.size} ditemukan",
                                    fontFamily = Lato,
                                    fontSize = 12.sp,
                                    color = colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        LazyVerticalGrid(
                            state = gridState,
                            columns = GridCells.Fixed(2),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            contentPadding = PaddingValues(bottom = bottomContentPadding + 16.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            items(
                                items = uiState.filteredPlaces,
                                key = { it.id }
                            ) { place ->
                                FavoritePlaceCard(
                                    place = place,
                                    onToggleFavorite = { onToggleFavorite(place.id) },
                                    onPlaceClick = { onPlaceClick(place.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FavoritePlaceCard(
    place: Place,
    onToggleFavorite: () -> Unit,
    onPlaceClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val starColor = starAccentColor()

    Surface(
        onClick = onPlaceClick,
        shape = RoundedCornerShape(18.dp),
        color = colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(bottom = 10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(126.dp)
            ) {
                JelajahKotaAsyncImage(
                    imageUrl = place.imageUrl,
                    fallbackResId = place.imageResId,
                    contentDescription = place.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                // Full 48dp touch area wrapping a 32dp dark-mode-safe circular heart badge
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(48.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(colorScheme.surface.copy(alpha = 0.90f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Favorite,
                            contentDescription = "Hapus ${place.name} dari favorit",
                            tint = HeartRed,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }

                if (place.hasLiveRating) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = colorScheme.surface.copy(alpha = 0.90f),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = null,
                                tint = starColor,
                                modifier = Modifier.size(11.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = formatRating(place.rating.toFloat()),
                                fontFamily = Lato,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = place.name,
                fontFamily = JosefinSans,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 10.dp)
            )

            Spacer(modifier = Modifier.height(3.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.LocationOn,
                    contentDescription = null,
                    tint = colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(12.dp)
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = place.city.ifBlank { place.location },
                    fontFamily = Lato,
                    fontWeight = FontWeight.Normal,
                    fontSize = 11.sp,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (place.ticketPrice.isNotBlank()) {
                Spacer(modifier = Modifier.height(5.dp))
                val shortPrice = place.ticketPrice.substringBefore("/").substringBefore("(").trim()
                Text(
                    text = shortPrice,
                    fontFamily = Lato,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp)
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun FavoritesScreenPreview() {
    JelajahKotaTheme {
        FavoritesScreen(
            uiState = FavoritesUiState(
                favoritePlaces = listOf(
                    Place(
                        id = "1",
                        name = "Coban Rondo",
                        city = "Kabupaten Malang",
                        location = "Pujon, Kabupaten Malang",
                        ticketPrice = "Rp 35.000",
                        rating = 4.8,
                        reviewCount = 12,
                        imageResId = R.drawable.img_destination_waterfall
                    )
                )
            ),
            onSearchQueryChange = {},
            onToggleFavorite = {},
            onPlaceClick = {},
            onExploreClick = {}
        )
    }
}
