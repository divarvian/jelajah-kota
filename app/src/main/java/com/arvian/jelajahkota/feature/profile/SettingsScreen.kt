package com.arvian.jelajahkota.feature.profile

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.Email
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arvian.jelajahkota.R
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaPasswordTextField
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaTextField
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaTopAppBar
import com.arvian.jelajahkota.core.designsystem.component.LegalDocumentTab
import com.arvian.jelajahkota.core.designsystem.component.LegalInfoDialog
import com.arvian.jelajahkota.core.designsystem.component.PasswordStrengthChecklist
import com.arvian.jelajahkota.core.designsystem.theme.JelajahKotaTheme
import com.arvian.jelajahkota.core.designsystem.theme.JosefinSans
import com.arvian.jelajahkota.core.designsystem.theme.Lato
import com.arvian.jelajahkota.core.domain.validation.AuthValidator
import com.arvian.jelajahkota.navigation.AppSnackbarRequest

@Composable
fun SettingsRoute(
    viewModel: ProfileViewModel,
    modifier: Modifier = Modifier,
    onNavigateBack: () -> Unit = {},
    onAccountDeleted: () -> Unit = onNavigateBack,
    onShowMessage: (String) -> Unit = {},
    onShowSnackbar: (AppSnackbarRequest) -> Unit = { onShowMessage(it.message) }
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // Re-sync OS permissions whenever user returns from Android App Settings.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.syncSystemPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(uiState.actionMessage) {
        val message = uiState.actionMessage ?: return@LaunchedEffect
        viewModel.consumeActionMessage()
        onShowMessage(message)
    }

    LaunchedEffect(uiState.accountDeleted) {
        if (uiState.accountDeleted) {
            viewModel.consumeAccountDeleted()
            onAccountDeleted()
        }
    }

    val showGpsOffSnackbar: () -> Unit = {
        onShowSnackbar(
            AppSnackbarRequest(
                message = "Izin lokasi aktif, tetapi layanan lokasi (GPS) di perangkatmu sedang mati.",
                actionLabel = "Aktifkan GPS",
                onAction = { openDeviceLocationSettings(context) }
            )
        )
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.toggleLocation(true)
            if (!viewModel.isDeviceLocationEnabled()) {
                showGpsOffSnackbar()
            } else {
                onShowMessage("Akses lokasi aktif. Jarak destinasi kini ditampilkan.")
            }
        } else {
            viewModel.toggleLocation(false)
            val activity = context.findActivity()
            val permanentlyDenied = activity != null &&
                !ActivityCompat.shouldShowRequestPermissionRationale(
                    activity,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            if (permanentlyDenied) {
                onShowSnackbar(
                    AppSnackbarRequest(
                        message = "Izin lokasi diblokir sistem. Aktifkan lewat Pengaturan Aplikasi.",
                        actionLabel = "Buka Pengaturan",
                        onAction = { openAppSettings(context) }
                    )
                )
            } else {
                onShowMessage("Izin lokasi tidak aktif. Menampilkan destinasi Malang Raya secara default.")
            }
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
            val activity = context.findActivity()
            val permanentlyDenied = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                activity != null &&
                !ActivityCompat.shouldShowRequestPermissionRationale(
                    activity,
                    Manifest.permission.POST_NOTIFICATIONS
                )
            if (permanentlyDenied) {
                onShowSnackbar(
                    AppSnackbarRequest(
                        message = "Izin notifikasi diblokir sistem. Aktifkan lewat Pengaturan Aplikasi.",
                        actionLabel = "Buka Pengaturan",
                        onAction = { openAppSettings(context) }
                    )
                )
            } else {
                onShowMessage("Izin notifikasi ditolak. Aktifkan jika ingin menerima pengingat.")
            }
        }
    }

    SettingsScreen(
        uiState = uiState,
        onToggleLocation = { enable ->
            if (enable && !viewModel.hasLocationPermission()) {
                locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
            } else {
                viewModel.toggleLocation(enable)
                if (enable && !viewModel.isDeviceLocationEnabled()) {
                    showGpsOffSnackbar()
                }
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
        onClearDialogError = viewModel::clearDialogError,
        onShowMessage = onShowMessage,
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
    onDismissError: () -> Unit = {},
    onClearDialogError: () -> Unit = {},
    onShowMessage: (String) -> Unit = {}
) {
    var showSupportDialog by rememberSaveable { mutableStateOf(false) }
    var showTermsDialog by rememberSaveable { mutableStateOf(false) }
    var showChangePasswordDialog by rememberSaveable { mutableStateOf(false) }
    var showDeleteAccountDialog by rememberSaveable { mutableStateOf(false) }
    val colorScheme = MaterialTheme.colorScheme
    val context = LocalContext.current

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
            Spacer(modifier = Modifier.height(8.dp))
            SwitchItemRow(
                title = "Mode Gelap",
                subtitle = "Gunakan tampilan gelap yang nyaman di malam hari",
                checked = uiState.darkModeEnabled,
                onCheckedChange = onToggleDarkMode
            )
            val locationSubtitle = when {
                uiState.effectiveLocationEnabled && !uiState.isDeviceLocationEnabled ->
                    "Aktif, nyalakan GPS perangkat agar jarak dan kota terbaca"
                uiState.effectiveLocationEnabled && !uiState.detectedCityName.isNullOrBlank() ->
                    "Aktif (${uiState.detectedCityName}), tampilkan jarak dan destinasi terdekat"
                else -> "Tampilkan jarak dan urutan destinasi terdekat"
            }
            SwitchItemRow(
                title = "Akses Lokasi",
                subtitle = locationSubtitle,
                checked = uiState.effectiveLocationEnabled,
                onCheckedChange = onToggleLocation
            )

            if (uiState.isLoggedIn) {
                Spacer(modifier = Modifier.height(18.dp))
                HorizontalDivider(color = colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(16.dp))

                SectionHeader(title = "Notifikasi")
                Spacer(modifier = Modifier.height(8.dp))
                SwitchItemRow(
                    title = "Pengingat Kunjungan",
                    subtitle = "Kirim pengingat sehari sebelum dan di hari kunjungan",
                    checked = uiState.effectivePlanRemindersEnabled,
                    onCheckedChange = onTogglePlanReminders
                )

                Spacer(modifier = Modifier.height(18.dp))
                HorizontalDivider(color = colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(16.dp))

                SectionHeader(title = "Keamanan Akun")
                Spacer(modifier = Modifier.height(8.dp))
                NavigationItemRow(
                    title = "Ubah Kata Sandi",
                    subtitle = "Ganti kata sandi akunmu secara berkala",
                    onClick = {
                        onDismissError()
                        showChangePasswordDialog = true
                    }
                )
                NavigationItemRow(
                    title = "Hapus Akun Permanen",
                    subtitle = "Hapus akun dan seluruh datamu secara permanen",
                    titleColor = colorScheme.error,
                    onClick = {
                        onDismissError()
                        showDeleteAccountDialog = true
                    }
                )
            }

            Spacer(modifier = Modifier.height(18.dp))
            HorizontalDivider(color = colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(16.dp))

            SectionHeader(title = "Dukungan & Legal")
            Spacer(modifier = Modifier.height(8.dp))
            NavigationItemRow(
                title = "Kontak Dukungan",
                subtitle = SUPPORT_EMAIL,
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
            onClearError = onClearDialogError,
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
            onClearError = onClearDialogError,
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
        AlertDialog(
            onDismissRequest = { showSupportDialog = false },
            containerColor = colorScheme.surface,
            titleContentColor = colorScheme.onSurface,
            textContentColor = colorScheme.onSurfaceVariant,
            title = {
                Text(
                    text = "Kontak Dukungan",
                    fontFamily = JosefinSans,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Kirim pertanyaan, laporan kendala, atau usulan destinasi ke $SUPPORT_EMAIL.",
                        fontFamily = Lato,
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )
                    Text(
                        text = "Layanan tersedia Senin - Jumat, 09.00 - 17.00 WIB.",
                        fontFamily = Lato,
                        fontSize = 12.sp,
                        color = colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSupportDialog = false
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
                TextButton(onClick = { showSupportDialog = false }) {
                    Text("Tutup", fontFamily = Lato, color = colorScheme.onSurfaceVariant)
                }
            }
        )
    }

    if (showTermsDialog) {
        LegalInfoDialog(
            section = LegalDocumentTab.BOTH,
            onDismiss = { showTermsDialog = false }
        )
    }
}

@Composable
private fun ChangePasswordDialog(
    isSaving: Boolean,
    errorMessage: String?,
    onClearError: () -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (current: String, new: String, confirm: String) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    var currentPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }

    val newFocusRequester = remember { FocusRequester() }
    val confirmFocusRequester = remember { FocusRequester() }
    val validation = remember(newPassword) { AuthValidator.evaluatePassword(newPassword) }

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
                    onValueChange = {
                        currentPassword = it
                        onClearError()
                    },
                    label = "Kata Sandi Saat Ini",
                    placeholder = "Masukkan kata sandi lama",
                    enabled = !isSaving,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(onNext = { newFocusRequester.requestFocus() })
                )
                JelajahKotaPasswordTextField(
                    value = newPassword,
                    onValueChange = {
                        newPassword = it
                        onClearError()
                    },
                    label = "Kata Sandi Baru",
                    placeholder = "Minimal 8 karakter",
                    enabled = !isSaving,
                    modifier = Modifier.focusRequester(newFocusRequester),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(onNext = { confirmFocusRequester.requestFocus() })
                )
                PasswordStrengthChecklist(validation = validation)
                JelajahKotaPasswordTextField(
                    value = confirmPassword,
                    onValueChange = {
                        confirmPassword = it
                        onClearError()
                    },
                    label = "Konfirmasi Kata Sandi Baru",
                    placeholder = "Ulangi kata sandi baru",
                    enabled = !isSaving,
                    modifier = Modifier.focusRequester(confirmFocusRequester),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { if (!isSaving) onConfirm(currentPassword, newPassword, confirmPassword) }
                    )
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
    onClearError: () -> Unit,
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
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Akun, profil, favorit, jadwal, ulasan, dan foto unggahanmu akan dihapus permanen dan tidak bisa dikembalikan.",
                    fontFamily = Lato,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = colorScheme.onSurfaceVariant
                )
                JelajahKotaTextField(
                    value = confirmText,
                    onValueChange = {
                        confirmText = it
                        onClearError()
                    },
                    label = "Ketik ${ProfileViewModel.DELETE_CONFIRM_KEYWORD} untuk konfirmasi",
                    placeholder = ProfileViewModel.DELETE_CONFIRM_KEYWORD,
                    enabled = !isDeleting,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(
                        onDone = { if (!isDeleting && keywordMatched) onConfirm(confirmText) }
                    )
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
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontFamily = Lato,
                fontWeight = FontWeight.Bold,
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

        Spacer(modifier = Modifier.width(12.dp))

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
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(12.dp))
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onCheckedChange
            )
            .padding(horizontal = 6.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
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
                fontSize = 12.sp,
                color = colorScheme.onSurfaceVariant
            )
        }

        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colorScheme.onPrimary,
                checkedTrackColor = colorScheme.primary,
                uncheckedThumbColor = colorScheme.onSurfaceVariant,
                uncheckedTrackColor = colorScheme.surfaceContainerHigh,
                uncheckedBorderColor = colorScheme.outlineVariant
            )
        )
    }
}

private fun openAppSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", context.packageName, null)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}

private fun openDeviceLocationSettings(context: Context) {
    val intent = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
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
