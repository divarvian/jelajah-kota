package com.arvian.jelajahkota.core.domain.model

data class AppSettings(
    val locationEnabled: Boolean = false,
    val darkModeEnabled: Boolean = false,
    val planRemindersEnabled: Boolean = false
)
