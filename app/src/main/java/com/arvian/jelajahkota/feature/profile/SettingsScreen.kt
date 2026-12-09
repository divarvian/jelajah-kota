package com.arvian.jelajahkota.feature.profile

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arvian.jelajahkota.R
import com.arvian.jelajahkota.core.designsystem.component.InfoModalDialog
import com.arvian.jelajahkota.core.designsystem.component.InfoSection
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaPasswordTextField
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaTextField
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaTopAppBar
import com.arvian.jelajahkota.core.designsystem.theme.JelajahKotaTheme
import com.arvian.jelajahkota.core.designsystem.theme.JosefinSans
import com.arvian.jelajahkota.core.designsystem.theme.Lato

@Composable
fun SettingsRoute(
    viewModel: ProfileViewModel,
    modifier: Modifier = Modifier,
    onNavigateBack: () -> Unit = {},
    onAccountDeleted: () -> Unit = onNavigateBack,
    onShowMessage: (String) -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.actionMessage) {
        val message = uiState.actionMessage
        if (message != null) {
            viewModel.consumeActionMessage()
            onShowMessage(message)
        }
    }

    LaunchedEffect(uiState.accountDeleted) {
        if (uiState.accountDeleted) {
            viewModel.consumeAccountDeleted()
            onAccountDeleted()
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.toggleLocation(true)
            onShowMessage("Akses lokasi aktif. Jarak destinasi kini ditampilkan.")
        } else {
            viewModel.toggleLocation(false)
            onShowMessage("Izin lokasi tidak aktif. Menampilkan destinasi Malang Raya secara default.")
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.togglePlanReminders(true)
            onShowMessage("Pengingat jadwal kunjungan (H-1 & Hari-H) aktif.")
        } else {
            viewModel.togglePlanReminders(false)
            onShowMessage("Izin notifikasi ditolak. Aktifkan di pengaturan perangkat jika ingin menerima pengingat.")
        }
    }

    SettingsScreen(
        uiState = uiState,
        onToggleLocation = { enable ->
            if (enable && !viewModel.hasLocationPermission()) {
                locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
            } else {
                viewModel.toggleLocation(enable)
            }
        },
        onToggleDarkMode = viewModel::toggleDarkMode,
        onTogglePlanReminders = { enable ->
            if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !viewModel.hasNotificationPermission()) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                viewModel.togglePlanReminders(enable)
                onShowMessage(
                    if (enable) "Pengingat jadwal kunjungan (H-1 & Hari-H) aktif."
                    else "Pengingat jadwal kunjungan dinonaktifkan."
                )
            }
        },
        onChangePassword = viewModel::changePassword,
        onDeleteAccount = viewModel::deleteAccount,
        onConsumePasswordChanged = viewModel::consumePasswordChanged,
        onDismissError = viewModel::clearError,
        onNavigateBack = onNavigateBack,
        modifier = modifier
    )
}

@Composable
fun SettingsScreen(
    uiState: ProfileUiState,
    onToggleLocation: (Boolean) -> Unit,
    onToggleDarkMode: (Boolean) -> Unit,
    onTogglePlanReminders: (Boolean) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    onChangePassword: (current: String, new: String, confirm: String) -> Unit = { _, _, _ -> },
    onDeleteAccount: (confirmKeyword: String) -> Unit = {},
    onConsumePasswordChanged: () -> Unit = {},
    onDismissError: () -> Unit = {}
) {
    var showSupportDialog by remember { mutableStateOf(false) }
    var showTermsDialog by remember { mutableStateOf(false) }
    var showChangePasswordDialog by remember { mutableStateOf(false) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }
    val colorScheme = MaterialTheme.colorScheme

    LaunchedEffect(uiState.passwordChanged) {
        if (uiState.passwordChanged) {
            showChangePasswordDialog = false
            onConsumePasswordChanged()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colorScheme.background)
    ) {
        JelajahKotaTopAppBar(
            title = stringResource(R.string.settings_title),
            onNavigateBack = onNavigateBack
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 8.dp)
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            SectionHeader(title = "Tampilan & Lokasi")
            Spacer(modifier = Modifier.height(10.dp))
            SwitchItemRow(
                title = "Mode Gelap",
                subtitle = "Gunakan tampilan gelap yang nyaman di malam hari",
                checked = uiState.darkModeEnabled,
                onCheckedChange = onToggleDarkMode
            )
            SwitchItemRow(
                title = "Akses Lokasi",
                subtitle = "Bantu tampilkan jarak & urutan destinasi terdekat",
                checked = uiState.locationEnabled,
                onCheckedChange = onToggleLocation
            )

            Spacer(modifier = Modifier.height(20.dp))
            HorizontalDivider(color = colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(16.dp))

            SectionHeader(title = "Notifikasi")
            Spacer(modifier = Modifier.height(10.dp))
            SwitchItemRow(
                title = "Pengingat Rencana Kunjungan (H-1)",
                subtitle = "Notifikasi lokal otomatis pada H-1 (09:00) dan Hari-H (07:00) jadwal wisata Anda",
                checked = uiState.planRemindersEnabled,
                onCheckedChange = onTogglePlanReminders
            )

            if (uiState.isLoggedIn) {
                Spacer(modifier = Modifier.height(20.dp))
                HorizontalDivider(color = colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(16.dp))

                SectionHeader(title = "Keamanan Akun")
                Spacer(modifier = Modifier.height(10.dp))
                NavigationItemRow(
                    title = "Ubah Kata Sandi",
                    subtitle = "Perbarui kata sandi dengan verifikasi sandi lama",
                    onClick = {
                        onDismissError()
                        showChangePasswordDialog = true
                    }
                )
                NavigationItemRow(
                    title = "Hapus Akun Permanen",
                    subtitle = "Hapus akun, profil, favorit, rencana, ulasan & foto unggahan",
                    titleColor = colorScheme.error,
                    onClick = {
                        onDismissError()
                        showDeleteAccountDialog = true
                    }
                )
            }

            Spacer(modifier = Modifier.height(20.dp))
            HorizontalDivider(color = colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(16.dp))

            SectionHeader(title = "Dukungan & Legal")
            Spacer(modifier = Modifier.height(10.dp))
            NavigationItemRow(
                title = "Kontak Dukungan",
                subtitle = "bantuan@jelajahkota.id",
                onClick = { showSupportDialog = true }
            )
            NavigationItemRow(
                title = "Ketentuan Layanan & Privasi",
                onClick = { showTermsDialog = true }
            )

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showChangePasswordDialog) {
        ChangePasswordDialog(
            isSaving = uiState.isSaving,
            errorMessage = uiState.dialogErrorMessage,
            onDismiss = {
                if (!uiState.isSaving) {
                    onDismissError()
                    showChangePasswordDialog = false
                }
            },
            onConfirm = onChangePassword
        )
    }

    if (showDeleteAccountDialog) {
        DeleteAccountDialog(
            isDeleting = uiState.isSaving,
            errorMessage = uiState.dialogErrorMessage,
            onDismiss = {
                if (!uiState.isSaving) {
                    onDismissError()
                    showDeleteAccountDialog = false
                }
            },
            onConfirm = onDeleteAccount
        )
    }

    if (showSupportDialog) {
        InfoModalDialog(
            title = "Kontak Dukungan",
            sections = listOf(
                InfoSection(
                    heading = "Email Dukungan",
                    body = "Kirim pertanyaan, laporan bug, atau usulan destinasi Kota Malang ke bantuan@jelajahkota.id."
                ),
                InfoSection(
                    heading = "Jam Operasional",
                    body = "Senin – Jumat, pukul 09.00 – 17.00 WIB."
                )
            ),
            onDismiss = { showSupportDialog = false }
        )
    }

    if (showTermsDialog) {
        InfoModalDialog(
            title = "Ketentuan Layanan & Privasi",
            sections = LegalTermsSections,
            onDismiss = { showTermsDialog = false }
        )
    }
}

internal val LegalTermsSections: List<InfoSection> = listOf(
    InfoSection(
        heading = "Konten Pengguna",
        body = "Ulasan dan foto pengunjung yang Anda unggah dapat dilihat oleh pengguna lain sebagai referensi wisata bersama nama tampilan & foto profil publik Anda. Anda memiliki kendali penuh untuk mengubah atau menghapus ulasan maupun foto milik Anda sendiri."
    ),
    InfoSection(
        heading = "Perlindungan Data Pribadi",
        body = "Email, nomor HP, tanggal lahir, jenis kelamin, daftar favorit, dan rencana kunjungan disimpan secara privat dan dilindungi kebijakan Row-Level Security (RLS) sehingga hanya pemilik akun yang dapat mengaksesnya."
    ),
    InfoSection(
        heading = "Penghapusan Akun",
        body = "Anda dapat menghapus akun secara permanen kapan saja melalui menu Pengaturan → Hapus Akun Permanen. Seluruh data dan file foto terkait akan dihapus dari server."
    )
)

@Composable
private fun ChangePasswordDialog(
    isSaving: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onConfirm: (current: String, new: String, confirm: String) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    var currentPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        containerColor = colorScheme.surface,
        title = {
            Text(
                text = "Ubah Kata Sandi",
                fontFamily = JosefinSans,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                JelajahKotaPasswordTextField(
                    value = currentPassword,
                    onValueChange = { currentPassword = it },
                    label = "Kata Sandi Saat Ini",
                    placeholder = "Masukkan kata sandi lama",
                    enabled = !isSaving
                )
                JelajahKotaPasswordTextField(
                    value = newPassword,
                    onValueChange = { newPassword = it },
                    label = "Kata Sandi Baru",
                    placeholder = "Minimal 8 karakter",
                    enabled = !isSaving
                )
                JelajahKotaPasswordTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it },
                    label = "Konfirmasi Kata Sandi Baru",
                    placeholder = "Ulangi kata sandi baru",
                    enabled = !isSaving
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
                onClick = { onConfirm(currentPassword, newPassword, confirmPassword) }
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
                Text("Batal", fontFamily = Lato, color = colorScheme.onSurfaceVariant)
            }
        }
    )
}

@Composable
private fun DeleteAccountDialog(
    isDeleting: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onConfirm: (confirmKeyword: String) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    var confirmText by remember { mutableStateOf("") }
    val keywordMatched = confirmText.trim().equals(ProfileViewModel.DELETE_CONFIRM_KEYWORD, ignoreCase = true)

    AlertDialog(
        onDismissRequest = { if (!isDeleting) onDismiss() },
        containerColor = colorScheme.surface,
        title = {
            Text(
                text = "Hapus Akun Permanen",
                fontFamily = JosefinSans,
                fontWeight = FontWeight.Bold,
                color = colorScheme.error
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Tindakan ini TIDAK dapat dibatalkan. Profil, foto avatar, daftar favorit, rencana kunjungan, seluruh ulasan, dan foto galeri yang Anda unggah akan dihapus permanen.",
                    fontFamily = Lato,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = colorScheme.onSurfaceVariant
                )
                JelajahKotaTextField(
                    value = confirmText,
                    onValueChange = { confirmText = it },
                    label = "Ketik ${ProfileViewModel.DELETE_CONFIRM_KEYWORD} untuk konfirmasi",
                    placeholder = ProfileViewModel.DELETE_CONFIRM_KEYWORD,
                    enabled = !isDeleting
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
                enabled = !isDeleting && keywordMatched,
                onClick = { onConfirm(confirmText) }
            ) {
                if (isDeleting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = colorScheme.error
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = if (isDeleting) "Menghapus..." else "Hapus Akun",
                    fontFamily = Lato,
                    fontWeight = FontWeight.Bold,
                    color = if (keywordMatched) colorScheme.error else colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                )
            }
        },
        dismissButton = {
            TextButton(enabled = !isDeleting, onClick = onDismiss) {
                Text("Batal", fontFamily = Lato, color = colorScheme.onSurfaceVariant)
            }
        }
    )
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        fontFamily = Lato,
        fontWeight = FontWeight.Bold,
        fontSize = 17.sp,
        color = MaterialTheme.colorScheme.onBackground
    )
}

@Composable
private fun NavigationItemRow(
    title: String,
    subtitle: String? = null,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontFamily = Lato,
                fontWeight = FontWeight.Medium,
                fontSize = 14.sp,
                color = titleColor
            )
            if (subtitle != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontFamily = Lato,
                    fontSize = 12.sp,
                    color = colorScheme.onSurfaceVariant
                )
            }
        }

        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
            contentDescription = null,
            tint = colorScheme.onSurfaceVariant,
            modifier = Modifier.size(14.dp)
        )
    }
}

@Composable
private fun SwitchItemRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                fontFamily = Lato,
                fontWeight = FontWeight.Medium,
                fontSize = 14.sp,
                color = colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                fontFamily = Lato,
                fontSize = 12.sp,
                color = colorScheme.onSurfaceVariant
            )
        }

        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colorScheme.onPrimary,
                checkedTrackColor = colorScheme.primary,
                uncheckedThumbColor = colorScheme.surface,
                uncheckedTrackColor = colorScheme.surfaceVariant
            )
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun SettingsScreenPreview() {
    JelajahKotaTheme {
        SettingsScreen(
            uiState = ProfileUiState(),
            onToggleLocation = {},
            onToggleDarkMode = {},
            onTogglePlanReminders = {},
            onNavigateBack = {}
        )
    }
}
