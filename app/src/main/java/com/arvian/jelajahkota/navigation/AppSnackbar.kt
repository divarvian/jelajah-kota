package com.arvian.jelajahkota.navigation

import androidx.compose.material3.SnackbarDuration

/**
 * Structured snackbar payload supporting optional inline actions ("Urungkan", "Coba Lagi",
 * "Buka Pengaturan") and automatic dismissal of any stale previous snackbar.
 */
data class AppSnackbarRequest(
    val message: String,
    val actionLabel: String? = null,
    val duration: SnackbarDuration = if (actionLabel != null) SnackbarDuration.Long else SnackbarDuration.Short,
    val onAction: (() -> Unit)? = null
)
