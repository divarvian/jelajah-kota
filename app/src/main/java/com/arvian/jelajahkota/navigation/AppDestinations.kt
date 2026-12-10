package com.arvian.jelajahkota.navigation

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import kotlinx.serialization.Serializable

// ----------------------------------------------------
// Splash & Onboarding Destinations
// ----------------------------------------------------
@Serializable
data object SplashDestination

@Serializable
data object OnboardingDestination

// ----------------------------------------------------
// Auth Flow Destinations
// ----------------------------------------------------
@Serializable
data class SignInDestination(val initialEmail: String = "")

@Serializable
data object SignUpDestination

@Serializable
data object ForgotPasswordDestination

@Serializable
data class OtpVerificationDestination(val email: String)

@Serializable
data class ResetPasswordDestination(val email: String)

@Serializable
data class PasswordUpdatedDestination(val email: String = "")

// ----------------------------------------------------
// Top-Level Main Shell (Hosts 5 Bottom-Nav Tabs)
// ----------------------------------------------------
@Serializable
data object MainShellDestination

// ----------------------------------------------------
// Destination Detail & Planning Destinations
// ----------------------------------------------------
@Serializable
data class PlaceDetailDestination(val placeId: String)

@Serializable
data object ManagePlacesDestination

@Serializable
data class PlaceFormDestination(val placeId: String? = null)

@Serializable
data class VisitPlanDetailDestination(val planId: String)

@Serializable
data class DatePickerDestination(
    val placeId: String,
    val initialStartEpochDay: Long? = null,
    val initialEndEpochDay: Long? = null,
    val initialVisitorCount: Int = 1,
    val initialNotes: String = ""
)

@Serializable
data class PlanConfirmationDestination(
    val placeId: String,
    val startEpochDay: Long,
    val endEpochDay: Long,
    val initialVisitorCount: Int = 1,
    val initialNotes: String = ""
)

// ----------------------------------------------------
// Reviews & Visitor Gallery Destinations
// ----------------------------------------------------
@Serializable
data class ReviewsDestination(val placeId: String)

@Serializable
data object MyReviewsDestination

@Serializable
data class PlaceGalleryDestination(val placeId: String)

@Serializable
data class CommunityGalleryDestination(val showMineOnly: Boolean = false)

// ----------------------------------------------------
// Settings & Profile Edit Destinations
// ----------------------------------------------------
@Serializable
data object SettingsDestination

@Serializable
data object EditProfileDestination

@Serializable
data object AvatarUploadDestination

// ----------------------------------------------------
// Helper Extensions for Route Classification
// ----------------------------------------------------
fun NavDestination?.isMainShell(): Boolean = this?.hasRoute<MainShellDestination>() == true

fun NavDestination?.snackbarBottomPadding(): Dp = when {
    this == null -> 16.dp
    hasRoute<MainShellDestination>() -> 76.dp
    hasRoute<PlaceDetailDestination>() -> 88.dp
    hasRoute<ReviewsDestination>() -> 88.dp
    hasRoute<PlaceGalleryDestination>() -> 88.dp
    hasRoute<CommunityGalleryDestination>() -> 88.dp
    else -> 16.dp
}
