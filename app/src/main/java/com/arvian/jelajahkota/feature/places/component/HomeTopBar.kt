package com.arvian.jelajahkota.feature.places.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaUserAvatar
import com.arvian.jelajahkota.core.designsystem.theme.Lato
import com.arvian.jelajahkota.core.domain.model.User

@Composable
fun HomeTopBar(
    user: User?,
    unreadNotificationsCount: Int,
    onProfileClick: () -> Unit,
    onLocationClick: () -> Unit,
    onNotificationClick: () -> Unit,
    modifier: Modifier = Modifier,
    selectedCityName: String? = null
) {
    val colorScheme = MaterialTheme.colorScheme
    val displayName = user?.fullName?.ifBlank { "Penjelajah" } ?: "Penjelajah"
    val isCityFiltered = !selectedCityName.isNullOrBlank()
    val locationLabel = selectedCityName?.takeIf { it.isNotBlank() } ?: "Semua Wilayah"

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 22.dp, end = 18.dp, top = 10.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onProfileClick)
                    .semantics { contentDescription = "Buka profil $displayName" },
                contentAlignment = Alignment.Center
            ) {
                JelajahKotaUserAvatar(
                    avatarUrl = user?.avatarUrl,
                    fullName = user?.fullName,
                    size = 44.dp,
                    contentDescription = null
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(role = Role.Button, onClick = onProfileClick)
                        .padding(horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Hai, ",
                        fontFamily = Lato,
                        fontWeight = FontWeight.Normal,
                        fontSize = 16.sp,
                        color = colorScheme.onBackground
                    )
                    Text(
                        text = displayName,
                        fontFamily = Lato,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (isCityFiltered) {
                                colorScheme.primaryContainer.copy(alpha = 0.7f)
                            } else {
                                colorScheme.surfaceVariant.copy(alpha = 0.7f)
                            }
                        )
                        .clickable(role = Role.Button, onClick = onLocationClick)
                        .semantics(mergeDescendants = true) {
                            contentDescription = "Pilih wilayah destinasi, saat ini $locationLabel"
                        }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocationOn,
                        contentDescription = null,
                        tint = if (isCityFiltered) colorScheme.primary else colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = locationLabel,
                        fontFamily = Lato,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = if (isCityFiltered) colorScheme.onPrimaryContainer else colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = null,
                        tint = if (isCityFiltered) colorScheme.primary else colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        val bellCd = if (unreadNotificationsCount > 0) {
            "Pengingat kunjungan, $unreadNotificationsCount jadwal mendekat"
        } else {
            "Pengingat kunjungan"
        }

        Box(
            modifier = Modifier.size(48.dp),
            contentAlignment = Alignment.Center
        ) {
            IconButton(
                onClick = onNotificationClick,
                modifier = Modifier
                    .size(48.dp)
                    .semantics { contentDescription = bellCd }
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Notifications,
                        contentDescription = null,
                        tint = colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (unreadNotificationsCount > 0) {
                val badgeText = if (unreadNotificationsCount > 9) "9+" else unreadNotificationsCount.toString()
                val isSingleChar = badgeText.length == 1
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 2.dp, end = 2.dp)
                        .then(
                            if (isSingleChar) {
                                Modifier.size(18.dp)
                            } else {
                                Modifier.defaultMinSize(minWidth = 22.dp, minHeight = 18.dp)
                            }
                        )
                        .clip(CircleShape)
                        .background(colorScheme.primary)
                        .border(1.5.dp, colorScheme.background, CircleShape)
                        .padding(horizontal = if (isSingleChar) 0.dp else 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = badgeText,
                        fontFamily = Lato,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                        lineHeight = 10.sp,
                        maxLines = 1,
                        color = colorScheme.onPrimary
                    )
                }
            }
        }
    }
}
