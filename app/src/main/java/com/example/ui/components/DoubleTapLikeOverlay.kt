package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.CrimsonError
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Instagram-style animated heart burst overlay triggered whenever [burstTrigger] increments (> 0).
 * Safe against rapid repeated double taps: every increment restarts the spring pop & fade cleanly.
 */
@Composable
fun DoubleTapHeartOverlay(
    burstTrigger: Int,
    modifier: Modifier = Modifier,
    heartSize: Dp = 96.dp
) {
    if (burstTrigger <= 0) return

    val scale = remember(burstTrigger) { Animatable(0.25f) }
    val alpha = remember(burstTrigger) { Animatable(0f) }

    LaunchedEffect(burstTrigger) {
        scale.snapTo(0.25f)
        alpha.snapTo(0f)
        val popJob = launch {
            scale.animateTo(
                targetValue = 1.12f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
            scale.animateTo(
                targetValue = 0.96f,
                animationSpec = tween(durationMillis = 120)
            )
        }
        alpha.animateTo(1f, animationSpec = tween(durationMillis = 90))
        popJob.join()
        delay(280L)
        launch {
            scale.animateTo(1.28f, animationSpec = tween(durationMillis = 220))
        }
        alpha.animateTo(0f, animationSpec = tween(durationMillis = 220))
    }

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Default.Favorite,
            contentDescription = null,
            tint = Color.Black.copy(alpha = 0.30f),
            modifier = Modifier
                .size(heartSize + 6.dp)
                .scale(scale.value)
                .alpha(alpha.value)
        )
        Icon(
            imageVector = Icons.Default.Favorite,
            contentDescription = null,
            tint = CrimsonError,
            modifier = Modifier
                .size(heartSize)
                .scale(scale.value)
                .alpha(alpha.value)
        )
    }
}
