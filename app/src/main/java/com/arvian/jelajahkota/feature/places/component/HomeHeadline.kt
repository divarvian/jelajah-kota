package com.arvian.jelajahkota.feature.places.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arvian.jelajahkota.core.designsystem.theme.BrandOrangeHeadline
import com.arvian.jelajahkota.core.designsystem.theme.Lato
import com.arvian.jelajahkota.core.designsystem.theme.LocalIsDarkTheme

@Composable
fun HomeHeadline(
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val highlightColor = if (isDark) MaterialTheme.colorScheme.secondary else BrandOrangeHeadline

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 6.dp)
    ) {
        Text(
            text = "Eksplorasi Destinasi Sudut",
            fontFamily = Lato,
            fontWeight = FontWeight.Normal,
            fontSize = 24.sp,
            lineHeight = 30.sp,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = "Kotamu!",
            fontFamily = Lato,
            fontWeight = FontWeight.Bold,
            fontSize = 24.sp,
            lineHeight = 30.sp,
            color = highlightColor
        )
    }
}
