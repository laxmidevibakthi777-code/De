package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

val LogoYellow = Color(0xFFFFD400)

@Composable
fun DesiRideSplashAnimation(
  onAnimationFinished: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val fullText = "Desiride"
  var visibleCharCount by remember { mutableIntStateOf(0) }
  var isTypingComplete by remember { mutableStateOf(false) }
  val containerAlpha = remember { Animatable(0f) }

  val cursorTransition = rememberInfiniteTransition(label = "splash_cursor")
  val cursorAlpha by cursorTransition.animateFloat(
    initialValue = 1f,
    targetValue = 0.15f,
    animationSpec =
      infiniteRepeatable(
        animation = tween(durationMillis = 360),
        repeatMode = RepeatMode.Reverse,
      ),
    label = "splash_cursor_alpha",
  )

  LaunchedEffect(Unit) {
    containerAlpha.animateTo(
      targetValue = 1f,
      animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
    )
    for (i in 1..fullText.length) {
      visibleCharCount = i
      delay(115L)
    }
    isTypingComplete = true
    delay(550L)
    containerAlpha.animateTo(
      targetValue = 0f,
      animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
    )
    onAnimationFinished()
  }

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(Color.Black)
        .semantics { contentDescription = "Desiride" }
        .testTag("desiride_splash_screen"),
    contentAlignment = Alignment.Center,
  ) {
    val currentDesiLength = visibleCharCount.coerceAtMost(4)
    val currentRideLength = (visibleCharCount - 4).coerceAtLeast(0).coerceAtMost(4)

    val desiSub = "Desi".take(currentDesiLength)
    val rideSub = "ride".take(currentRideLength)

    Row(
      modifier = Modifier.alpha(containerAlpha.value),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (desiSub.isNotEmpty()) {
        Text(
          text = desiSub,
          color = Color.White,
          fontSize = 54.sp,
          fontWeight = FontWeight.Bold,
          letterSpacing = (-1.2).sp,
          modifier = Modifier.testTag("splash_text_desi"),
        )
      }
      if (rideSub.isNotEmpty()) {
        Text(
          text = rideSub,
          color = LogoYellow,
          fontSize = 54.sp,
          fontWeight = FontWeight.Bold,
          letterSpacing = (-1.2).sp,
          modifier = Modifier.testTag("splash_text_ride"),
        )
      }
      if (!isTypingComplete) {
        Text(
          text = "|",
          color = LogoYellow,
          fontSize = 50.sp,
          fontWeight = FontWeight.Light,
          modifier = Modifier.alpha(cursorAlpha).testTag("splash_typing_cursor"),
        )
      }
    }
  }
}
