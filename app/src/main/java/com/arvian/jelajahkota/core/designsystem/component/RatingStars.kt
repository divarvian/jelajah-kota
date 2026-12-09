package com.arvian.jelajahkota.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.StarHalf
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arvian.jelajahkota.core.designsystem.theme.Lato
import com.arvian.jelajahkota.core.designsystem.theme.StarYellow
import com.arvian.jelajahkota.core.designsystem.theme.starAccentColor
import com.arvian.jelajahkota.core.domain.validation.ReviewValidator
import java.util.Locale
import kotlin.math.floor

/** Standard 1-decimal rating display across all screens (e.g. "4.8"). */
fun formatRating(rating: Float): String = String.format(Locale.US, "%.1f", rating.coerceIn(0f, 5f))

/**
 * Consistent read-only 5-star rating display supporting half-stars (0.25..0.74 -> half star, >=0.75 -> full)
 * so a 4.9 rating accurately renders 5 full stars instead of truncating to 4.
 */
@Composable
fun RatingStarsBar(
    rating: Float,
    modifier: Modifier = Modifier,
    starSize: Dp = 15.dp,
    spacing: Dp = 1.dp,
    onDarkOverlay: Boolean = false,
    filledTint: Color = if (onDarkOverlay) StarYellow else starAccentColor(),
    emptyTint: Color = if (onDarkOverlay) Color.White.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant
) {
    val clamped = rating.coerceIn(0f, 5f)
    val baseFull = floor(clamped).toInt()
    val remainder = clamped - baseFull
    val fullStars = if (remainder >= 0.75f) (baseFull + 1).coerceAtMost(5) else baseFull
    val hasHalfStar = remainder in 0.25f..0.749f && fullStars < 5

    Row(
        modifier = modifier.semantics(mergeDescendants = true) {
            contentDescription = "Rating ${formatRating(clamped)} dari 5 bintang"
        },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing)
    ) {
        for (index in 1..5) {
            val icon = when {
                index <= fullStars -> Icons.Rounded.Star
                index == fullStars + 1 && hasHalfStar -> Icons.AutoMirrored.Rounded.StarHalf
                else -> Icons.Outlined.StarOutline
            }
            val tint = if (index <= fullStars || (index == fullStars + 1 && hasHalfStar)) {
                filledTint
            } else {
                emptyTint
            }
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(starSize)
            )
        }
    }
}

/**
 * Pure Star Bounce interactive 1..5 rating picker:
 * - Full 48.dp touch targets per star for WCAG/Fitts compliance.
 * - Zero square/circle outer ripple (`indication = null`) — tactile spring scale bounce,
 *   subtle haptic tick, and smooth color transition directly on the star icon itself.
 * - Accessible radio-group semantics announcing `"X dari 5 bintang"` + verbal label.
 */
@Composable
fun InteractiveStarRatingBar(
    selectedRating: Int,
    onRatingSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    showVerbalLabel: Boolean = true
) {
    val colorScheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val filledStarColor = starAccentColor()
    val emptyStarColor = colorScheme.onSurfaceVariant.copy(alpha = 0.55f)

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .selectableGroup()
                .semantics {
                    stateDescription = if (selectedRating in 1..5) {
                        "$selectedRating dari 5 bintang, ${ReviewValidator.ratingLabel(selectedRating)}"
                    } else {
                        "Belum memilih bintang"
                    }
                },
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            for (star in 1..5) {
                val isFilled = star <= selectedRating
                val isSelectedStar = star == selectedRating
                val interactionSource = remember { MutableInteractionSource() }
                val isPressed by interactionSource.collectIsPressedAsState()

                val scale by animateFloatAsState(
                    targetValue = when {
                        isPressed -> 0.80f
                        isSelectedStar -> 1.14f
                        else -> 1.0f
                    },
                    animationSpec = spring(
                        dampingRatio = 0.52f,
                        stiffness = 620f
                    ),
                    label = "star_bounce_$star"
                )

                val tint by animateColorAsState(
                    targetValue = if (isFilled) filledStarColor else emptyStarColor,
                    animationSpec = tween(durationMillis = 160),
                    label = "star_tint_$star"
                )

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .selectable(
                            selected = isSelectedStar,
                            enabled = enabled,
                            role = Role.RadioButton,
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onRatingSelected(star)
                            }
                        )
                        .semantics {
                            contentDescription = "$star dari 5 bintang"
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isFilled) Icons.Rounded.Star else Icons.Outlined.StarOutline,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier
                            .size(36.dp)
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                            }
                    )
                }
            }
        }

        if (showVerbalLabel) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (selectedRating in 1..5) {
                    "$selectedRating/5 • ${ReviewValidator.ratingLabel(selectedRating)}"
                } else {
                    ReviewValidator.ratingLabel(0)
                },
                fontFamily = Lato,
                fontWeight = if (selectedRating in 1..5) FontWeight.Bold else FontWeight.Normal,
                fontSize = 13.sp,
                color = if (selectedRating in 1..5) filledStarColor else colorScheme.onSurfaceVariant
            )
        }
    }
}
