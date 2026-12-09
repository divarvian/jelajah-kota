package com.arvian.jelajahkota.feature.onboarding

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.arvian.jelajahkota.R
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaLocalImage
import com.arvian.jelajahkota.core.designsystem.theme.BrandBluePrimary
import com.arvian.jelajahkota.core.designsystem.theme.JelajahKotaTheme
import com.arvian.jelajahkota.core.designsystem.theme.JosefinSans
import com.arvian.jelajahkota.core.designsystem.theme.SplashGradientBottom
import com.arvian.jelajahkota.core.designsystem.theme.SplashGradientMid
import com.arvian.jelajahkota.core.designsystem.theme.SplashGradientTop
import com.arvian.jelajahkota.core.designsystem.theme.White
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Composable
fun SplashScreen(
    onSplashFinished: () -> Unit,
    modifier: Modifier = Modifier,
    isReadyToProceed: Boolean = true,
    splashDelayMillis: Long = 700L
) {
    val alphaAnim = remember { Animatable(0f) }
    val scaleAnim = remember { Animatable(0.92f) }
    val currentOnSplashFinished by rememberUpdatedState(onSplashFinished)
    val currentIsReady by rememberUpdatedState(isReadyToProceed)
    val view = LocalView.current

    // Force white status-bar icons on top of the dark blue splash scrim.
    DisposableEffect(view) {
        val window = view.context.findActivity()?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val previousLightStatusBars = controller?.isAppearanceLightStatusBars
        if (controller != null) {
            controller.isAppearanceLightStatusBars = false
        }
        onDispose {
            if (controller != null && previousLightStatusBars != null) {
                controller.isAppearanceLightStatusBars = previousLightStatusBars
            }
        }
    }

    LaunchedEffect(Unit) {
        coroutineScope {
            launch {
                alphaAnim.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing)
                )
            }
            launch {
                scaleAnim.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing)
                )
            }
        }
        delay(splashDelayMillis)
        snapshotFlow { currentIsReady }.first { it }
        currentOnSplashFinished()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BrandBluePrimary)
    ) {
        JelajahKotaLocalImage(
            drawableResId = R.drawable.bg_splash_city,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            SplashGradientTop,
                            SplashGradientMid,
                            SplashGradientBottom
                        )
                    )
                )
        )

        Row(
            modifier = Modifier
                .align(Alignment.Center)
                .alpha(alphaAnim.value)
                .scale(scaleAnim.value)
                .padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = "JelajahKota",
                fontFamily = JosefinSans,
                fontWeight = FontWeight.Bold,
                fontSize = 40.sp,
                color = White,
                letterSpacing = (-0.5).sp,
                maxLines = 1,
                softWrap = false
            )

            Spacer(modifier = Modifier.width(8.dp))

            Image(
                painter = painterResource(id = R.drawable.ic_map_pin_3d),
                contentDescription = "Pin Lokasi JelajahKota",
                modifier = Modifier.size(42.dp)
            )
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Preview(name = "Splash Reference 393x852", widthDp = 393, heightDp = 852, showBackground = true)
@Composable
private fun SplashScreenPreview() {
    JelajahKotaTheme {
        SplashScreen(onSplashFinished = {})
    }
}
