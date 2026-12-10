package com.arvian.jelajahkota.feature.places

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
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
import com.arvian.jelajahkota.core.common.location.UserCoordinates
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaAsyncImage
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaOutlinedButton
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaPrimaryButton
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaTab
import com.arvian.jelajahkota.core.designsystem.component.formatRating
import com.arvian.jelajahkota.core.designsystem.theme.JelajahKotaTheme
import com.arvian.jelajahkota.core.designsystem.theme.JosefinSans
import com.arvian.jelajahkota.core.designsystem.theme.Lato
import com.arvian.jelajahkota.core.designsystem.theme.White
import com.arvian.jelajahkota.core.designsystem.theme.starAccentColor
import com.arvian.jelajahkota.core.domain.model.CityDestination
import com.arvian.jelajahkota.core.domain.model.Place
import com.arvian.jelajahkota.core.domain.model.VisitorPhoto
import com.arvian.jelajahkota.core.domain.model.User
import com.arvian.jelajahkota.core.domain.model.VisitPlan
import com.arvian.jelajahkota.feature.places.component.CategorySection
import com.arvian.jelajahkota.feature.places.component.CitySelectorSection
import com.arvian.jelajahkota.feature.places.component.HomeHeadline
import com.arvian.jelajahkota.feature.places.component.HomeSearchBar
import com.arvian.jelajahkota.feature.places.component.HomeTopBar
import com.arvian.jelajahkota.feature.places.component.PopularPlacesSection
import com.arvian.jelajahkota.navigation.AppSnackbarRequest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeRoute(
    viewModel: HomeViewModel,
    modifier: Modifier = Modifier,
    bottomContentPadding: Dp = 0.dp,
    reselectEvents: Flow<JelajahKotaTab> = emptyFlow(),
    onNavigateToPlaceDetail: (String) -> Unit = {},
    onNavigateToCommunityGallery: () -> Unit = {},
    onNavigateToPlans: () -> Unit = {},
    onNavigateToSettings: () -> Unit = {},
    onNavigateToSignIn: () -> Unit = {},
    onNavigateToProfile: () -> Unit = {},
    onShowSnackbar: (AppSnackbarRequest) -> Unit = {},
    onNavigateToExplore: (
        query: String,
        city: String?,
        category: String?,
        sortOptionName: String?,
        autoFocusSearch: Boolean
    ) -> Unit = { _, _, _, _, _ -> }
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val scrollState = rememberScrollState()
    val lifecycleOwner = LocalLifecycleOwner.current
    var showRemindersSheet by rememberSaveable { mutableStateOf(false) }
    var showCityPickerSheet by rememberSaveable { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.syncNotificationPermissionStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(reselectEvents) {
        reselectEvents.collect { tab ->
            if (tab == JelajahKotaTab.BERANDA) {
                scrollState.animateScrollTo(0)
            }
        }
    }

    LaunchedEffect(uiState.errorMessage) {
        val error = uiState.errorMessage ?: return@LaunchedEffect
        viewModel.consumeErrorMessage()
        onShowSnackbar(
            AppSnackbarRequest(
                message = error,
                actionLabel = "Coba Lagi",
                onAction = viewModel::onRefresh
            )
        )
    }

    HomeScreen(
        uiState = uiState,
        scrollState = scrollState,
        onSearchClick = {
            onNavigateToExplore(
                "",
                uiState.selectedCityName,
                uiState.selectedCategoryName,
                null,
                true
            )
        },
        onLocationClick = { showCityPickerSheet = true },
        onCityExploreClick = { city ->
            onNavigateToExplore(
                "",
                city.name,
                null,
                null,
                false
            )
        },
        onCategoryClick = viewModel::onCategorySelected,
        onClearFilters = viewModel::onClearFilters,
        onPlaceClick = { place -> onNavigateToPlaceDetail(place.id) },
        onUpcomingPlanClick = onNavigateToPlans,
        onSeeAllPopularClick = {
            onNavigateToExplore(
                "",
                uiState.selectedCityName,
                uiState.selectedCategoryName,
                ExploreSortOption.POPULAR.name,
                false
            )
        },
        onSeeAllRecommendedClick = {
            val sortName = if (uiState.userLocation != null) {
                ExploreSortOption.NEAREST.name
            } else {
                ExploreSortOption.RATING_DESC.name
            }
            onNavigateToExplore(
                "",
                uiState.selectedCityName,
                uiState.selectedCategoryName,
                sortName,
                false
            )
        },
        onProfileClick = onNavigateToProfile,
        onSeeAllGalleryClick = onNavigateToCommunityGallery,
        onNotificationClick = {
            viewModel.syncNotificationPermissionStatus()
            showRemindersSheet = true
        },
        onRefresh = viewModel::onRefresh,
        bottomContentPadding = bottomContentPadding,
        modifier = modifier
    )

    if (showCityPickerSheet) {
        CityPickerBottomSheet(
            cities = uiState.activeCities,
            placeCountByCity = uiState.placeCountByCity,
            totalPlacesCount = uiState.allPlaces.size,
            selectedCityName = uiState.selectedCityName,
            detectedCityName = uiState.detectedCityName,
            onDismiss = { showCityPickerSheet = false },
            onSelectCity = { selectedCity ->
                showCityPickerSheet = false
                viewModel.setSelectedCity(selectedCity)
            }
        )
    }

    if (showRemindersSheet) {
        UpcomingRemindersBottomSheet(
            isLoggedIn = uiState.user != null,
            effectiveRemindersActive = uiState.effectiveRemindersActive,
            hasNotificationPermission = uiState.hasNotificationPermission,
            upcomingPlans = uiState.upcomingReminders,
            onDismiss = { showRemindersSheet = false },
            onPlaceClick = { placeId ->
                showRemindersSheet = false
                onNavigateToPlaceDetail(placeId)
            },
            onExploreClick = {
                showRemindersSheet = false
                onNavigateToExplore("", null, null, null, false)
            },
            onViewAllPlans = {
                showRemindersSheet = false
                onNavigateToPlans()
            },
            onOpenSettings = {
                showRemindersSheet = false
                onNavigateToSettings()
            },
            onSignInClick = {
                showRemindersSheet = false
                onNavigateToSignIn()
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CityPickerBottomSheet(
    cities: List<CityDestination>,
    placeCountByCity: Map<String, Int>,
    totalPlacesCount: Int,
    selectedCityName: String?,
    detectedCityName: String?,
    onDismiss: () -> Unit,
    onSelectCity: (String?) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val matchedDetectedCity = remember(detectedCityName, cities) {
        val raw = detectedCityName?.trim()?.lowercase()?.takeIf { it.isNotBlank() } ?: return@remember null
        val cleaned = raw.removePrefix("kota ").removePrefix("kab. ").removePrefix("kabupaten ").trim()
        cities.firstOrNull { city ->
            val nameLower = city.name.lowercase()
            val nameClean = nameLower.removePrefix("kota ").removePrefix("kab. ").removePrefix("kabupaten ").trim()
            nameLower == raw || nameClean == cleaned || nameLower.contains(cleaned) || raw.contains(nameClean)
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = "Pilih Wilayah",
                fontFamily = JosefinSans,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Tampilkan destinasi di wilayah pilihanmu",
                fontFamily = Lato,
                fontSize = 13.sp,
                color = colorScheme.onSurfaceVariant
            )

            if (!detectedCityName.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(14.dp))
                val isDetectedActive = matchedDetectedCity != null &&
                    selectedCityName.equals(matchedDetectedCity.name, ignoreCase = true)
                Surface(
                    onClick = {
                        if (matchedDetectedCity != null) {
                            onSelectCity(matchedDetectedCity.name)
                        } else {
                            onSelectCity(null)
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    border = BorderStroke(
                        width = if (isDetectedActive) 1.5.dp else 1.dp,
                        color = if (isDetectedActive) colorScheme.primary else colorScheme.outlineVariant
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(colorScheme.primary.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MyLocation,
                                contentDescription = null,
                                tint = colorScheme.primary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Lokasimu sekarang",
                                fontFamily = Lato,
                                fontSize = 11.sp,
                                color = colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = detectedCityName,
                                fontFamily = Lato,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (matchedDetectedCity != null) {
                                    "Ketuk untuk melihat destinasi di ${matchedDetectedCity.name}"
                                } else {
                                    "Menampilkan jarak terdekat dari posisimu"
                                },
                                fontFamily = Lato,
                                fontSize = 11.sp,
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                        if (isDetectedActive) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Terpilih",
                                tint = colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            val allSelected = selectedCityName.isNullOrBlank()
            Surface(
                onClick = { onSelectCity(null) },
                shape = RoundedCornerShape(14.dp),
                color = if (allSelected) colorScheme.primaryContainer.copy(alpha = 0.65f) else colorScheme.surfaceContainerLow,
                border = BorderStroke(
                    width = if (allSelected) 1.5.dp else 1.dp,
                    color = if (allSelected) colorScheme.primary else colorScheme.outlineVariant
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Explore,
                            contentDescription = null,
                            tint = colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Semua Wilayah",
                            fontFamily = Lato,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = colorScheme.onSurface
                        )
                        if (totalPlacesCount > 0) {
                            Text(
                                text = "$totalPlacesCount destinasi",
                                fontFamily = Lato,
                                fontSize = 12.sp,
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (allSelected) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Terpilih",
                            tint = colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            if (cities.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    cities.forEach { city ->
                        val isSelected = selectedCityName.equals(city.name, ignoreCase = true)
                        val count = placeCountByCity[city.name.lowercase()] ?: 0
                        Surface(
                            onClick = { onSelectCity(city.name) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) {
                                colorScheme.primaryContainer.copy(alpha = 0.65f)
                            } else {
                                colorScheme.surfaceContainerLow
                            },
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) colorScheme.primary else colorScheme.outlineVariant
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                JelajahKotaAsyncImage(
                                    imageUrl = city.imageUrl,
                                    fallbackResId = city.imageResId,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = city.name,
                                        fontFamily = Lato,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = colorScheme.onSurface
                                    )
                                    if (count > 0) {
                                        Text(
                                            text = "$count tempat",
                                            fontFamily = Lato,
                                            fontSize = 12.sp,
                                            color = colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Terpilih",
                                        tint = colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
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
private fun UpcomingRemindersBottomSheet(
    isLoggedIn: Boolean,
    effectiveRemindersActive: Boolean,
    hasNotificationPermission: Boolean,
    upcomingPlans: List<VisitPlan>,
    onDismiss: () -> Unit,
    onPlaceClick: (String) -> Unit,
    onExploreClick: () -> Unit,
    onViewAllPlans: () -> Unit,
    onOpenSettings: () -> Unit,
    onSignInClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val today = remember { LocalDate.now() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Pengingat Kunjungan",
                    fontFamily = JosefinSans,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = colorScheme.onSurface
                )
                if (isLoggedIn) {
                    TextButton(onClick = onOpenSettings) {
                        Text(
                            text = "Atur",
                            fontFamily = Lato,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.primary
                        )
                    }
                }
            }

            if (isLoggedIn) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (effectiveRemindersActive) colorScheme.primaryContainer else colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (effectiveRemindersActive) {
                                Icons.Default.NotificationsActive
                            } else {
                                Icons.Default.NotificationsOff
                            },
                            contentDescription = null,
                            tint = if (effectiveRemindersActive) {
                                colorScheme.onPrimaryContainer
                            } else {
                                colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        val statusText = when {
                            effectiveRemindersActive -> "Notifikasi lokal H-1 (09:00) & Hari-H (07:00) aktif."
                            !hasNotificationPermission -> "Izin notifikasi sistem belum aktif. Ketuk \"Atur\" untuk mengaktifkan."
                            else -> "Notifikasi pengingat H-1 belum aktif. Ketuk \"Atur\" untuk mengaktifkan."
                        }
                        Text(
                            text = statusText,
                            fontFamily = Lato,
                            fontSize = 12.sp,
                            color = if (effectiveRemindersActive) {
                                colorScheme.onPrimaryContainer
                            } else {
                                colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            } else {
                Spacer(modifier = Modifier.height(8.dp))
            }

            if (!isLoggedIn) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Masuk untuk melihat pengingat jadwal kunjungan dan menerima notifikasi H-1.",
                        fontFamily = Lato,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    JelajahKotaPrimaryButton(
                        text = "Masuk / Daftar",
                        onClick = onSignInClick
                    )
                }
            } else if (upcomingPlans.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = null,
                            tint = colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Belum ada jadwal mendatang",
                        fontFamily = JosefinSans,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Simpan rencana kunjungan dari halaman detail destinasi agar pengingat muncul di sini.",
                        fontFamily = Lato,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    JelajahKotaPrimaryButton(
                        text = "Jelajahi Destinasi",
                        onClick = onExploreClick
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    upcomingPlans.take(4).forEach { plan ->
                        val isOngoing = plan.isOngoingOn(today)
                        val daysLeft = plan.daysUntilStart(today)
                        val countdownLabel = when {
                            isOngoing -> "Sedang Berlangsung"
                            daysLeft == 0L -> "Hari Ini!"
                            daysLeft == 1L -> "Besok!"
                            daysLeft in 2L..7L -> "Dalam $daysLeft hari"
                            else -> plan.startDate
                        }
                        Surface(
                            onClick = { onPlaceClick(plan.placeId) },
                            shape = RoundedCornerShape(14.dp),
                            color = colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                JelajahKotaAsyncImage(
                                    imageUrl = plan.imageUrl,
                                    fallbackResId = plan.imageResId,
                                    contentDescription = plan.placeName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = plan.placeName,
                                        fontFamily = Lato,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${plan.startDate}, ${plan.visitorCount} orang",
                                        fontFamily = Lato,
                                        fontSize = 12.sp,
                                        color = colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = countdownLabel,
                                        fontFamily = Lato,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        color = colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                JelajahKotaOutlinedButton(
                    text = "Lihat Semua Jadwal (${upcomingPlans.size})",
                    onClick = onViewAllPlans
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    uiState: HomeUiState,
    onSearchClick: () -> Unit,
    onLocationClick: () -> Unit,
    onCityExploreClick: (CityDestination) -> Unit,
    onCategoryClick: (String?) -> Unit,
    onClearFilters: () -> Unit,
    onPlaceClick: (Place) -> Unit,
    onUpcomingPlanClick: () -> Unit,
    onSeeAllPopularClick: () -> Unit,
    onSeeAllRecommendedClick: () -> Unit,
    onProfileClick: () -> Unit,
    onNotificationClick: () -> Unit,
    modifier: Modifier = Modifier,
    scrollState: ScrollState = rememberScrollState(),
    onSeeAllGalleryClick: () -> Unit = {},
    onRefresh: () -> Unit = {},
    bottomContentPadding: Dp = 0.dp
) {
    val colorScheme = MaterialTheme.colorScheme

    if (uiState.isLoading) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(colorScheme.background),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = colorScheme.primary)
        }
        return
    }

    PullToRefreshBox(
        isRefreshing = uiState.isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier
            .fillMaxSize()
            .background(colorScheme.background)
            .statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
        ) {
            HomeTopBar(
                user = uiState.user,
                unreadNotificationsCount = uiState.unreadNotificationsCount,
                selectedCityName = uiState.selectedCityName,
                onProfileClick = onProfileClick,
                onLocationClick = onLocationClick,
                onNotificationClick = onNotificationClick
            )

            HomeHeadline()

            HomeSearchBar(onSearchClick = onSearchClick)

            if (uiState.categories.isNotEmpty()) {
                CategorySection(
                    categories = uiState.categories,
                    selectedCategoryName = uiState.selectedCategoryName,
                    onCategoryClick = onCategoryClick
                )
            }

            uiState.nearestUpcomingPlan?.let { upcomingPlan ->
                if (uiState.user != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    UpcomingPlanBanner(
                        plan = upcomingPlan,
                        onClick = onUpcomingPlanClick
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            if (uiState.allPlaces.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 28.dp, vertical = 44.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CloudOff,
                        contentDescription = null,
                        tint = colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Katalog Belum Dapat Dimuat",
                        fontFamily = JosefinSans,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Periksa koneksi internetmu lalu muat ulang katalog destinasi.",
                        fontFamily = Lato,
                        fontSize = 13.sp,
                        color = colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    JelajahKotaPrimaryButton(
                        text = "Muat Ulang",
                        onClick = onRefresh,
                        modifier = Modifier.width(180.dp)
                    )
                }
            } else {
                val popularTitle = when {
                    !uiState.selectedCityName.isNullOrBlank() && !uiState.selectedCategoryName.isNullOrBlank() ->
                        "${uiState.selectedCategoryName} di ${uiState.selectedCityName}"
                    !uiState.selectedCityName.isNullOrBlank() -> "Populer di ${uiState.selectedCityName}"
                    !uiState.selectedCategoryName.isNullOrBlank() -> "Pilihan ${uiState.selectedCategoryName}"
                    else -> "Destinasi Populer"
                }

                if (uiState.popularPlaces.isNotEmpty()) {
                    PopularPlacesSection(
                        places = uiState.popularPlaces,
                        title = popularTitle,
                        userLocation = uiState.userLocation,
                        onPlaceClick = onPlaceClick,
                        onSeeAllClick = onSeeAllPopularClick
                    )
                } else if (uiState.hasActiveFilter) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Belum ada destinasi untuk kombinasi filter ini.",
                            fontFamily = Lato,
                            fontSize = 13.sp,
                            color = colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        JelajahKotaOutlinedButton(
                            text = "Reset Filter",
                            onClick = onClearFilters
                        )
                    }
                }

                if (uiState.selectedCityName.isNullOrBlank() && uiState.activeCities.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    CitySelectorSection(
                        cities = uiState.activeCities,
                        placeCountByCity = uiState.placeCountByCity,
                        onCityClick = onCityExploreClick
                    )
                }

                if (uiState.recommendedPlaces.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    HomeRecommendedSection(
                        places = uiState.recommendedPlaces,
                        userLocation = uiState.userLocation,
                        onPlaceClick = onPlaceClick,
                        onSeeAllClick = onSeeAllRecommendedClick
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
                HomeVisitorMomentsSection(
                    photos = uiState.recentVisitorPhotos,
                    onSeeAllClick = onSeeAllGalleryClick
                )
            }

            Spacer(modifier = Modifier.height(bottomContentPadding + 16.dp))
        }
    }
}

@Composable
private fun HomeVisitorMomentsSection(
    photos: List<VisitorPhoto>,
    onSeeAllClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Momen Pengunjung",
                fontFamily = JosefinSans,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = colorScheme.onBackground,
                modifier = Modifier.weight(1f)
            )
            TextButton(
                onClick = onSeeAllClick,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "Lihat Semua",
                    fontFamily = Lato,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = colorScheme.primary
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        if (photos.isEmpty()) {
            Surface(
                onClick = onSeeAllClick,
                shape = RoundedCornerShape(16.dp),
                color = colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhotoLibrary,
                            contentDescription = null,
                            tint = colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Bagikan Momen Perjalananmu",
                            fontFamily = Lato,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = colorScheme.onSurface
                        )
                        Text(
                            text = "Lihat galeri komunitas atau unggah foto destinasi favoritmu.",
                            fontFamily = Lato,
                            fontSize = 11.sp,
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        } else {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(photos, key = { it.id }) { photo ->
                    Surface(
                        onClick = onSeeAllClick,
                        shape = RoundedCornerShape(16.dp),
                        color = colorScheme.surfaceVariant,
                        modifier = Modifier.size(width = 142.dp, height = 166.dp)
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
                                    .align(Alignment.BottomStart)
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))
                                        )
                                    )
                                    .padding(10.dp)
                            ) {
                                Column {
                                    if (photo.placeName.isNotBlank()) {
                                        Text(
                                            text = photo.placeName,
                                            fontFamily = Lato,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            color = White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = photo.uploaderName,
                                        fontFamily = Lato,
                                        fontSize = 10.sp,
                                        color = White.copy(alpha = 0.85f),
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

@Composable
private fun UpcomingPlanBanner(
    plan: VisitPlan,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val today = remember { LocalDate.now() }
    val isOngoing = plan.isOngoingOn(today)
    val days = plan.daysUntilStart(today)
    val countdownLabel = when {
        isOngoing -> "Hari ini"
        days == 0L -> "Hari ini"
        days == 1L -> "Besok"
        else -> "$days hari lagi"
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = colorScheme.primaryContainer.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, colorScheme.primary.copy(alpha = 0.22f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(colorScheme.primary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.CalendarMonth,
                    contentDescription = null,
                    tint = colorScheme.primary,
                    modifier = Modifier.size(19.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Jadwal terdekat",
                    fontFamily = Lato,
                    fontSize = 11.sp,
                    color = colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                )
                Text(
                    text = plan.placeName,
                    fontFamily = Lato,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${plan.startDate}, ${plan.visitorCount} orang",
                    fontFamily = Lato,
                    fontSize = 11.sp,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = colorScheme.primary
            ) {
                Text(
                    text = countdownLabel,
                    fontFamily = Lato,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    color = colorScheme.onPrimary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }

            Spacer(modifier = Modifier.width(4.dp))

            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun HomeRecommendedSection(
    places: List<Place>,
    userLocation: UserCoordinates?,
    onPlaceClick: (Place) -> Unit,
    onSeeAllClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (userLocation != null) "Rekomendasi Terdekat" else "Rekomendasi Untukmu",
                fontFamily = Lato,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = colorScheme.onBackground,
                modifier = Modifier.weight(1f)
            )

            TextButton(
                onClick = onSeeAllClick,
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "Lihat Semua",
                    fontFamily = Lato,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = colorScheme.primary
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            places.forEach { place ->
                val distanceLabel = userLocation?.let { coords ->
                    place.distanceKmFrom(coords.latitude, coords.longitude)?.let(Place::formatDistanceLabel)
                }
                HomeCompactPlaceCard(
                    place = place,
                    distanceLabel = distanceLabel,
                    onClick = { onPlaceClick(place) }
                )
            }
        }
    }
}

@Composable
private fun HomeCompactPlaceCard(
    place: Place,
    distanceLabel: String?,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val starColor = starAccentColor()

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = colorScheme.surfaceContainerLow,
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
                    .size(78.dp)
                    .clip(RoundedCornerShape(14.dp))
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = place.category.ifBlank { place.city },
                        fontFamily = Lato,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    if (place.hasLiveRating) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = null,
                                tint = starColor,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                text = formatRating(place.rating.toFloat()),
                                fontFamily = Lato,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = colorScheme.onSurface
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = place.name,
                    fontFamily = JosefinSans,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(2.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocationOn,
                        contentDescription = null,
                        tint = colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = place.city,
                        fontFamily = Lato,
                        fontSize = 11.sp,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (!distanceLabel.isNullOrBlank()) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = distanceLabel,
                            fontFamily = Lato,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }

                Spacer(modifier = Modifier.height(5.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val shortPrice = place.ticketPrice.substringBefore("/").substringBefore("(").trim()
                    Text(
                        text = shortPrice,
                        fontFamily = Lato,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.AccessTime,
                            contentDescription = null,
                            tint = colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(11.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = place.duration,
                            fontFamily = Lato,
                            fontSize = 11.sp,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun HomeScreenPreview() {
    JelajahKotaTheme {
        HomeScreen(
            uiState = HomeUiState(
                user = User(
                    id = "1",
                    fullName = "Arvian Diva",
                    email = "arvian@jelajahkota.id"
                )
            ),
            onSearchClick = {},
            onLocationClick = {},
            onCityExploreClick = {},
            onCategoryClick = {},
            onClearFilters = {},
            onPlaceClick = {},
            onUpcomingPlanClick = {},
            onSeeAllPopularClick = {},
            onSeeAllRecommendedClick = {},
            onProfileClick = {},
            onNotificationClick = {}
        )
    }
}
