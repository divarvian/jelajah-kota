package com.arvian.jelajahkota.feature.places.component

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arvian.jelajahkota.core.designsystem.theme.BrandOrangeHeadline
import com.arvian.jelajahkota.core.designsystem.theme.JosefinSans
import com.arvian.jelajahkota.core.designsystem.theme.LocalIsDarkTheme

@Composable
fun HomeHeadline(
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val highlightColor = if (isDark) MaterialTheme.colorScheme.secondary else BrandOrangeHeadline

    Text(
        text = buildAnnotatedString {
            append("Eksplorasi Sudut ")
            withStyle(SpanStyle(color = highlightColor, fontWeight = FontWeight.Bold)) {
                append("Kotamu")
            }
        },
        fontFamily = JosefinSans,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 4.dp)
    )
}
