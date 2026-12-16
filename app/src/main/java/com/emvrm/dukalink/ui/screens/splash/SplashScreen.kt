package com.emvrm.dukalink.ui.screens.splash

import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import com.emvrm.dukalink.R
import com.emvrm.dukalink.ui.theme.DarkBackground
import com.emvrm.dukalink.ui.theme.LightPurple
import kotlinx.coroutines.delay

private const val SKELETON_DURATION_MS = 1_050L
private const val REVEAL_DURATION_MS = 450
private const val SPLASH_DURATION_MS = 1_500L

@Composable
fun SplashScreen(onNavigate: () -> Unit) {
    val context = LocalContext.current
    val animationsEnabled = remember {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        ) > 0f
    }
    var showLogo by remember { mutableStateOf(!animationsEnabled) }

    LaunchedEffect(animationsEnabled) {
        if (animationsEnabled) {
            delay(SKELETON_DURATION_MS)
            showLogo = true
            delay(SPLASH_DURATION_MS - SKELETON_DURATION_MS)
        } else {
            delay(SPLASH_DURATION_MS)
        }
        onNavigate()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground),
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = showLogo,
            transitionSpec = {
                fadeIn(tween(REVEAL_DURATION_MS, easing = FastOutSlowInEasing)) togetherWith
                    fadeOut(tween(160, easing = FastOutSlowInEasing))
            },
            label = "splashBrandReveal"
        ) { logoVisible ->
            if (logoVisible) {
                Image(
                    painter = painterResource(R.drawable.dukalink_logo_transparent),
                    contentDescription = "DukaLink",
                    modifier = Modifier
                        .fillMaxWidth(0.9f)
                )
            } else {
                BrandSkeleton(animationsEnabled)
            }
        }
    }
}

@Composable
private fun BrandSkeleton(animationsEnabled: Boolean) {
    val transition = rememberInfiniteTransition(label = "brandSkeletonPulse")
    val pulse by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.75f,
        animationSpec = infiniteRepeatable(
            animation = tween(650, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "skeletonOpacity"
    )
    val opacity = if (animationsEnabled) pulse else 0.55f

    Image(
        painter = painterResource(R.drawable.dukalink_logo_transparent),
        contentDescription = null,
        colorFilter = ColorFilter.tint(LightPurple),
        modifier = Modifier
            .fillMaxWidth(0.9f)
            .alpha(opacity)
    )
}
