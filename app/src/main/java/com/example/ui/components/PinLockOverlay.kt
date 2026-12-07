package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.PinFlowMode
import com.example.ui.PinOverlayState
import com.example.ui.theme.HeaderSubtitleWhite
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.PinDotInactive
import com.example.ui.theme.PinErrorRose
import com.example.ui.theme.PinPadButtonBg
import com.example.ui.theme.PlusJakartaSans
import kotlin.math.roundToInt

@Composable
fun PinLockOverlay(
    state: PinOverlayState,
    onKeyPress: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (!state.visible) return

    val fc = LocalFinanceColors.current

    val overlayAlpha by animateFloatAsState(
        targetValue = if (state.closing) 0f else 1f,
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        label = "overlayAlpha"
    )
    val contentFade by animateFloatAsState(
        targetValue = if (state.closing) 0f else 1f,
        animationSpec = tween(durationMillis = 220),
        label = "pinContentFade"
    )
    val brandLift by animateDpAsState(
        targetValue = if (state.closing) (-96).dp else 0.dp,
        animationSpec = tween(durationMillis = 560, easing = FastOutSlowInEasing),
        label = "brandLift"
    )
    val bottomCorner by animateDpAsState(
        targetValue = if (state.closing) 32.dp else 0.dp,
        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
        label = "overlayCorner"
    )

    val shakeOffset = remember { Animatable(0f) }
    LaunchedEffect(state.shakeCounter) {
        if (state.shakeCounter > 0) {
            listOf(-18f, 18f, -12f, 12f, -6f, 0f).forEach { target ->
                shakeOffset.animateTo(target, tween(45))
            }
        }
    }

    val showPinPad = state.mode != PinFlowMode.SPLASH_ONLY && state.mode != PinFlowMode.NONE

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { alpha = overlayAlpha }
            .clip(RoundedCornerShape(bottomStart = bottomCorner, bottomEnd = bottomCorner))
            .background(fc.header)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 28.dp, vertical = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.offset(y = brandLift)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(Color.White),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.brand_monogram),
                        color = fc.header,
                        fontFamily = PlusJakartaSans,
                        fontWeight = FontWeight.Bold,
                        fontSize = 28.sp
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                Column(horizontalAlignment = Alignment.Start) {
                    Text(
                        text = stringResource(R.string.brand_primary),
                        color = Color.White,
                        style = MaterialTheme.typography.displayLarge
                    )
                    Text(
                        text = stringResource(R.string.brand_secondary),
                        color = HeaderSubtitleWhite,
                        fontFamily = PlusJakartaSans,
                        fontWeight = FontWeight.Normal,
                        fontSize = 36.sp,
                        lineHeight = 40.sp,
                        letterSpacing = (-0.72).sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = state.subtitle,
                color = HeaderSubtitleWhite,
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .alpha(contentFade)
                    .testTag("pin_subtitle")
            )

            if (showPinPad) {
                Spacer(modifier = Modifier.height(22.dp))

                // 4 PIN dots
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier
                        .alpha(contentFade)
                        .offset { IntOffset(shakeOffset.value.roundToInt(), 0) }
                        .testTag("pin_dots")
                ) {
                    repeat(4) { idx ->
                        val filled = idx < state.enteredDigits.length
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(if (filled) Color.White else Color.Transparent)
                                .border(
                                    width = 1.5.dp,
                                    color = if (filled) Color.White else PinDotInactive,
                                    shape = CircleShape
                                )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = state.errorMessage,
                    color = PinErrorRose,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .height(20.dp)
                        .alpha(contentFade)
                        .testTag("pin_error_msg")
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Numeric keypad
                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("c", "0", "b")
                )

                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.alpha(contentFade)
                ) {
                    rows.forEach { rowKeys ->
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            rowKeys.forEach { key ->
                                PinPadKey(
                                    key = key,
                                    cancelVisible = state.cancelable,
                                    enabled = state.lockoutSecondsRemaining == 0 || key == "c",
                                    onClick = { onKeyPress(key) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PinPadKey(
    key: String,
    cancelVisible: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    if (key == "c" && !cancelVisible) {
        Spacer(modifier = Modifier.size(68.dp))
        return
    }

    val isAction = key == "c" || key == "b"
    Surface(
        color = if (isAction) Color.Transparent else PinPadButtonBg,
        shape = CircleShape,
        modifier = Modifier
            .size(68.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .testTag("pin_key_$key")
    ) {
        Box(contentAlignment = Alignment.Center) {
            when (key) {
                "c" -> Text(
                    text = stringResource(R.string.action_cancel),
                    color = Color.White,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium
                )
                "b" -> Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Backspace,
                    contentDescription = stringResource(R.string.cd_backspace),
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
                else -> Text(
                    text = key,
                    color = Color.White,
                    fontFamily = PlusJakartaSans,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Normal
                )
            }
        }
    }
}
