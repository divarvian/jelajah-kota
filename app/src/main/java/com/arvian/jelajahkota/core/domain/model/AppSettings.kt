package com.arvian.jelajahkota.core.domain.model

data class AppSettings(
    val locationEnabled: Boolean = true,
    val darkModeEnabled: Boolean = false,
    val planRemindersEnabled: Boolean = false
)
