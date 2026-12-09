package com.arvian.jelajahkota.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arvian.jelajahkota.core.designsystem.theme.JosefinSans
import com.arvian.jelajahkota.core.domain.validation.ProfileValidator

/**
 * Consistent user avatar across Home, Profile, Avatar Upload, Gallery, and Reviews:
 * - Renders the user's real uploaded photo when [avatarUrl] is present.
 * - Renders a cleanly scaled monogram badge (1 initial when size < 24dp, 1–2 initials otherwise).
 * - Renders [Icons.Rounded.Person] inside [primaryContainer] for Guest users.
 * - Uses [clearAndSetSemantics] so decorative avatars never leak raw monogram letters to TalkBack.
 */
@Composable
fun JelajahKotaUserAvatar(
    avatarUrl: String?,
    fullName: String?,
    size: Dp,
    modifier: Modifier = Modifier,
    showBorder: Boolean = false,
    contentDescription: String? = "Foto profil"
) {
    val colorScheme = MaterialTheme.colorScheme
    val cleanUrl = avatarUrl?.trim().takeIf { !it.isNullOrBlank() && !it.startsWith("local://") }
    val rawInitials = ProfileValidator.initialsForName(fullName)
    val displayInitials = if (size < 24.dp) rawInitials.take(1) else rawInitials

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(colorScheme.primaryContainer)
            .then(
                if (showBorder) {
                    Modifier.border(2.dp, colorScheme.primary, CircleShape)
                } else {
                    Modifier
                }
            )
            .clearAndSetSemantics {
                if (!contentDescription.isNullOrBlank()) {
                    this.contentDescription = contentDescription
                }
            },
        contentAlignment = Alignment.Center
    ) {
        when {
            cleanUrl != null -> {
                JelajahKotaAsyncImage(
                    imageUrl = cleanUrl,
                    fallbackResId = 0,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            displayInitials.isNotBlank() -> {
                val fontSizeSp = (size.value * 0.38f).coerceIn(8f, 44f).sp
                Text(
                    text = displayInitials,
                    fontFamily = JosefinSans,
                    fontWeight = FontWeight.Bold,
                    fontSize = fontSizeSp,
                    maxLines = 1,
                    softWrap = false,
                    color = colorScheme.onPrimaryContainer
                )
            }
            else -> {
                Icon(
                    imageVector = Icons.Rounded.Person,
                    contentDescription = null,
                    tint = colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(size * 0.52f)
                )
            }
        }
    }
}
