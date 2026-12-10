package com.arvian.jelajahkota.feature.profile

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arvian.jelajahkota.BuildConfig
import com.arvian.jelajahkota.R
import com.arvian.jelajahkota.core.designsystem.component.InfoModalDialog
import com.arvian.jelajahkota.core.designsystem.component.InfoSection
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaPrimaryButton
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaTab
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaTopAppBar
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaUserAvatar
import com.arvian.jelajahkota.core.designsystem.theme.JelajahKotaTheme
import com.arvian.jelajahkota.core.designsystem.theme.JosefinSans
import com.arvian.jelajahkota.core.designsystem.theme.Lato
import com.arvian.jelajahkota.core.domain.model.User
import com.arvian.jelajahkota.navigation.AppSnackbarRequest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

internal const val SUPPORT_EMAIL = "bantuan@jelajahkota.id"

internal fun launchSupportEmailOrCopy(context: Context, onFeedback: (String) -> Unit) {
    val mailIntent = Intent(Intent.ACTION_SENDTO).apply {
        data = "mailto:$SUPPORT_EMAIL".toUri()
        putExtra(Intent.EXTRA_SUBJECT, "Bantuan JelajahKota v${BuildConfig.VERSION_NAME}")
    }
    runCatching {
        context.startActivity(mailIntent)
    }.onFailure {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("Email Dukungan JelajahKota", SUPPORT_EMAIL))
        onFeedback("Email $SUPPORT_EMAIL disalin ke papan klip.")
    }
}

@Composable
fun ProfileRoute(
    viewModel: ProfileViewModel,
    modifier: Modifier = Modifier,
    bottomContentPadding: Dp = 0.dp,
    reselectEvents: Flow<JelajahKotaTab> = emptyFlow(),
    onNavigateToSignIn: () -> Unit = {},
    onNavigateToEditProfile: () -> Unit = {},
    onNavigateToAvatarUpload: () -> Unit = {},
    onNavigateToSettings: () -> Unit = {},
    onNavigateToFavorites: () -> Unit = {},
    onNavigateToPlans: () -> Unit = {},
    onNavigateToMyReviews: () -> Unit = {},
    onNavigateToCommunityGallery: () -> Unit = {},
    onNavigateToManagePlaces: () -> Unit = {},
    onShowMessage: (String) -> Unit = {},
    onShowSnackbar: (AppSnackbarRequest) -> Unit = { onShowMessage(it.message) },
    onSignedOut: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val scrollState = rememberScrollState()

    LaunchedEffect(reselectEvents) {
        reselectEvents.collect { tab ->
            if (tab == JelajahKotaTab.PROFILE) {
                scrollState.animateScrollTo(0)
            }
        }
    }

    LaunchedEffect(uiState.signedOut) {
        if (uiState.signedOut) {
            viewModel.consumeSignedOut()
            onSignedOut()
        }
    }

    LaunchedEffect(uiState.errorMessage) {
        val error = uiState.errorMessage ?: return@LaunchedEffect
        viewModel.clearError()
        onShowSnackbar(
            AppSnackbarRequest(
                message = error,
                actionLabel = "Coba Lagi",
                onAction = viewModel::refreshProfile
            )
        )
    }

    ProfileScreen(
        uiState = uiState,
        scrollState = scrollState,
        bottomContentPadding = bottomContentPadding,
        onRefresh = viewModel::refreshProfile,
        onNavigateToSignIn = onNavigateToSignIn,
        onNavigateToEditProfile = onNavigateToEditProfile,
        onNavigateToAvatarUpload = onNavigateToAvatarUpload,
        onNavigateToSettings = onNavigateToSettings,
        onNavigateToFavorites = onNavigateToFavorites,
        onNavigateToPlans = onNavigateToPlans,
        onNavigateToMyReviews = onNavigateToMyReviews,
        onNavigateToCommunityGallery = onNavigateToCommunityGallery,
        onNavigateToManagePlaces = onNavigateToManagePlaces,
        onShowMessage = onShowMessage,
        onSignOutClick = viewModel::signOut,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    uiState: ProfileUiState,
    modifier: Modifier = Modifier,
    scrollState: ScrollState = rememberScrollState(),
    bottomContentPadding: Dp = 0.dp,
    onRefresh: () -> Unit = {},
    onNavigateToSignIn: () -> Unit = {},
    onNavigateToEditProfile: () -> Unit = {},
    onNavigateToAvatarUpload: () -> Unit = {},
    onNavigateToSettings: () -> Unit = {},
    onNavigateToFavorites: () -> Unit = {},
    onNavigateToPlans: () -> Unit = {},
    onNavigateToMyReviews: () -> Unit = {},
    onNavigateToCommunityGallery: () -> Unit = {},
    onNavigateToManagePlaces: () -> Unit = {},
    onShowMessage: (String) -> Unit = {},
    onSignOutClick: () -> Unit = {}
) {
    var showLogoutDialog by rememberSaveable { mutableStateOf(false) }
    var showHelpDialog by rememberSaveable { mutableStateOf(false) }
    var showAboutDialog by rememberSaveable { mutableStateOf(false) }
    val colorScheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val user = uiState.user

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colorScheme.background)
    ) {
        JelajahKotaTopAppBar(
            title = stringResource(R.string.profile_title),
            isTitleCentered = true
        )

        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                if (user == null) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(76.dp)
                                    .clip(CircleShape)
                                    .background(colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Person,
                                    contentDescription = null,
                                    tint = colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(38.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Text(
                                text = "Jelajahi Sebagai Tamu",
                                fontFamily = JosefinSans,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp,
                                color = colorScheme.onSurface
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            Text(
                                text = "Masuk atau buat akun untuk menyimpan destinasi favorit, mengatur jadwal kunjungan, menulis ulasan, dan berbagi foto wisata.",
                                fontFamily = Lato,
                                fontSize = 13.sp,
                                lineHeight = 19.sp,
                                color = colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(18.dp))

                            JelajahKotaPrimaryButton(
                                text = "Masuk / Daftar",
                                onClick = onNavigateToSignIn
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(22.dp))
                } else {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            // Separate circular ripples for avatar & camera badge (zero square ripple)
                            Box(
                                contentAlignment = Alignment.BottomEnd,
                                modifier = Modifier.size(84.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(80.dp)
                                        .align(Alignment.Center)
                                        .clip(CircleShape)
                                        .clickable(role = Role.Button, onClick = onNavigateToAvatarUpload)
                                ) {
                                    JelajahKotaUserAvatar(
                                        avatarUrl = user.avatarUrl,
                                        fullName = user.fullName,
                                        size = 80.dp,
                                        showBorder = true,
                                        contentDescription = "Ganti foto profil"
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(colorScheme.primary)
                                        .clickable(role = Role.Button, onClick = onNavigateToAvatarUpload),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CameraAlt,
                                        contentDescription = "Ganti Foto",
                                        tint = colorScheme.onPrimary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            Text(
                                text = user.fullName,
                                fontFamily = JosefinSans,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp,
                                color = colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(3.dp))

                            Text(
                                text = user.email,
                                fontFamily = Lato,
                                fontSize = 13.sp,
                                color = colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            val detectedCity = uiState.detectedCityName
                                ?.takeIf { uiState.effectiveLocationEnabled && it.isNotBlank() }
                            if (user.city.isNotBlank() || detectedCity != null) {
                                Spacer(modifier = Modifier.height(8.dp))

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    if (user.city.isNotBlank()) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(colorScheme.primaryContainer)
                                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.LocationOn,
                                                contentDescription = null,
                                                tint = colorScheme.onPrimaryContainer,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = user.city,
                                                fontFamily = Lato,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.sp,
                                                color = colorScheme.onPrimaryContainer,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    if (detectedCity != null) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(colorScheme.secondaryContainer)
                                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.MyLocation,
                                                contentDescription = null,
                                                tint = colorScheme.onSecondaryContainer,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "Saat ini di $detectedCity",
                                                fontFamily = Lato,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.sp,
                                                color = colorScheme.onSecondaryContainer,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }

                            if (user.bio.isNotBlank()) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = user.bio,
                                    fontFamily = Lato,
                                    fontSize = 12.sp,
                                    color = colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    lineHeight = 16.sp
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    // Interactive Activity Statistics Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ProfileStatCard(
                            count = uiState.favoritesCount.toString(),
                            label = "Favorit",
                            onClick = onNavigateToFavorites,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        ProfileStatCard(
                            count = uiState.plansCount.toString(),
                            label = "Rencana",
                            onClick = onNavigateToPlans,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        ProfileStatCard(
                            count = uiState.reviewsCount.toString(),
                            label = "Ulasan",
                            onClick = onNavigateToMyReviews,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    Text(
                        text = "Aktivitas Saya",
                        fontFamily = JosefinSans,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, colorScheme.outlineVariant)
                    ) {
                        Column {
                            ProfileMenuItem(
                                icon = Icons.Default.FavoriteBorder,
                                title = "Tempat Favorit",
                                subtitle = "Destinasi yang kamu simpan",
                                onClick = onNavigateToFavorites
                            )
                            HorizontalDivider(thickness = 0.5.dp, color = colorScheme.outlineVariant)
                            ProfileMenuItem(
                                icon = Icons.Default.CalendarMonth,
                                title = "Rencana Kunjungan",
                                subtitle = "Jadwal dan rute wisata aktif",
                                onClick = onNavigateToPlans
                            )
                            HorizontalDivider(thickness = 0.5.dp, color = colorScheme.outlineVariant)
                            ProfileMenuItem(
                                icon = Icons.Default.RateReview,
                                title = "Ulasan Saya",
                                subtitle = "Kelola ulasan dan rating yang kamu tulis",
                                onClick = onNavigateToMyReviews
                            )
                            HorizontalDivider(thickness = 0.5.dp, color = colorScheme.outlineVariant)
                            ProfileMenuItem(
                                icon = Icons.Default.PhotoLibrary,
                                title = "Galeri Pengunjung",
                                subtitle = "Lihat momen komunitas dan kelola fotomu",
                                onClick = onNavigateToCommunityGallery
                            )
                        }
                    }

                    if (user.isAdmin) {
                        Spacer(modifier = Modifier.height(20.dp))
                        Text(
                            text = "Administrasi",
                            fontFamily = JosefinSans,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, colorScheme.outlineVariant)
                        ) {
                            ProfileMenuItem(
                                icon = Icons.Rounded.AdminPanelSettings,
                                title = "Kelola Katalog",
                                subtitle = "Tambah, ubah, dan atur publikasi destinasi",
                                onClick = onNavigateToManagePlaces
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))
                }

                Text(
                    text = if (user != null) "Pengaturan Akun" else "Pengaturan & Informasi",
                    fontFamily = JosefinSans,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(8.dp))

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, colorScheme.outlineVariant)
                ) {
                    Column {
                        if (user != null) {
                            ProfileMenuItem(
                                icon = Icons.Default.Edit,
                                title = "Ubah Profil",
                                subtitle = "Nama, nomor telepon, dan biodata",
                                onClick = onNavigateToEditProfile
                            )
                            HorizontalDivider(thickness = 0.5.dp, color = colorScheme.outlineVariant)
                        }
                        ProfileMenuItem(
                            icon = Icons.Default.Settings,
                            title = "Preferensi & Notifikasi",
                            subtitle = "Mode gelap, lokasi, dan pemberitahuan",
                            onClick = onNavigateToSettings
                        )
                        HorizontalDivider(thickness = 0.5.dp, color = colorScheme.outlineVariant)
                        ProfileMenuItem(
                            icon = Icons.AutoMirrored.Filled.HelpOutline,
                            title = "Bantuan & FAQ",
                            subtitle = "Pertanyaan seputar panduan JelajahKota",
                            onClick = { showHelpDialog = true }
                        )
                        HorizontalDivider(thickness = 0.5.dp, color = colorScheme.outlineVariant)
                        ProfileMenuItem(
                            icon = Icons.Default.Info,
                            title = "Tentang Aplikasi",
                            subtitle = "JelajahKota versi ${BuildConfig.VERSION_NAME} (Kota Malang)",
                            onClick = { showAboutDialog = true }
                        )
                    }
                }

                if (user != null) {
                    Spacer(modifier = Modifier.height(20.dp))

                    Surface(
                        onClick = { showLogoutDialog = true },
                        enabled = !uiState.isSigningOut,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = colorScheme.errorContainer,
                        border = BorderStroke(1.dp, colorScheme.error.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = null,
                                tint = colorScheme.onErrorContainer,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (uiState.isSigningOut) "Sedang Keluar..." else "Keluar dari Akun",
                                fontFamily = Lato,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = colorScheme.onErrorContainer
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(bottomContentPadding + 16.dp))
            }
        }
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            containerColor = colorScheme.surface,
            titleContentColor = colorScheme.onSurface,
            textContentColor = colorScheme.onSurfaceVariant,
            title = {
                Text(
                    text = "Konfirmasi Keluar",
                    fontFamily = JosefinSans,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Yakin ingin keluar dari akun JelajahKota?",
                    fontFamily = Lato,
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                        onSignOutClick()
                    }
                ) {
                    Text(
                        text = "Ya, Keluar",
                        fontFamily = Lato,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text(
                        text = "Batal",
                        fontFamily = Lato,
                        color = colorScheme.onSurface
                    )
                }
            }
        )
    }

    if (showHelpDialog) {
        AlertDialog(
            onDismissRequest = { showHelpDialog = false },
            containerColor = colorScheme.surface,
            titleContentColor = colorScheme.onSurface,
            textContentColor = colorScheme.onSurfaceVariant,
            title = {
                Text(
                    text = "Bantuan & FAQ",
                    fontFamily = JosefinSans,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HelpSectionItem(
                        heading = "Apakah saya harus masuk untuk melihat wisata?",
                        body = "Tidak. Kamu bisa menjelajahi katalog destinasi, melihat detail tempat, membuka galeri, dan membaca ulasan sebagai Tamu."
                    )
                    HelpSectionItem(
                        heading = "Kapan saya perlu masuk akun?",
                        body = "Masuk akun dibutuhkan saat menyimpan destinasi ke Favorit, menjadwalkan Rencana Kunjungan, menulis atau mengubah ulasan, dan mengunggah foto pengunjung."
                    )
                    HelpSectionItem(
                        heading = "Hubungi Tim JelajahKota",
                        body = "Butuh bantuan lebih lanjut atau ingin menyarankan destinasi baru? Hubungi kami di $SUPPORT_EMAIL."
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showHelpDialog = false
                        launchSupportEmailOrCopy(context, onShowMessage)
                    }
                ) {
                    Icon(
                        imageVector = Icons.Default.Email,
                        contentDescription = null,
                        tint = colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Kirim Email",
                        fontFamily = Lato,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.primary
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showHelpDialog = false }) {
                    Text(
                        text = "Tutup",
                        fontFamily = Lato,
                        color = colorScheme.onSurfaceVariant
                    )
                }
            }
        )
    }

    if (showAboutDialog) {
        InfoModalDialog(
            title = "Tentang JelajahKota",
            sections = listOf(
                InfoSection(
                    heading = "JelajahKota v${BuildConfig.VERSION_NAME}",
                    body = "Panduan eksplorasi kota yang membantumu menemukan destinasi menarik, menyusun jadwal kunjungan, serta berbagi ulasan dan foto perjalanan."
                ),
                InfoSection(
                    heading = "Lisensi Font",
                    body = "Font Josefin Sans dan Lato digunakan di bawah lisensi SIL Open Font License (OFL)."
                )
            ),
            onDismiss = { showAboutDialog = false }
        )
    }
}

@Composable
private fun HelpSectionItem(heading: String, body: String) {
    val colorScheme = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            text = heading,
            fontFamily = Lato,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            color = colorScheme.onSurface
        )
        Text(
            text = body,
            fontFamily = Lato,
            fontSize = 12.sp,
            lineHeight = 18.sp,
            color = colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ProfileStatCard(
    count: String,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme

    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 14.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = count,
                fontFamily = JosefinSans,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                fontFamily = Lato,
                fontSize = 11.sp,
                color = colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ProfileMenuItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column {
                Text(
                    text = title,
                    fontFamily = Lato,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontFamily = Lato,
                    fontSize = 11.sp,
                    color = colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
            contentDescription = null,
            tint = colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
            modifier = Modifier.size(14.dp)
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ProfileScreenPreview() {
    JelajahKotaTheme {
        ProfileScreen(
            uiState = ProfileUiState(
                user = User(
                    id = "1",
                    fullName = "Arvian Diva",
                    email = "arvian@jelajahkota.id",
                    city = "Kota Malang"
                )
            )
        )
    }
}
