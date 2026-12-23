package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.BodyFontFamily
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.SplashNavy
import com.example.ui.theme.SplashYellow
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val TITLE_TEXT = "Sistem Informasi Inspeksi\nLapangan"
private const val SUBTITLE_TEXT = "Bendung • Saluran Irigasi • Pintu Air"

@Composable
fun PuprSplashOverlay(
  visible: Boolean,
  onFinished: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val logoScale = remember { Animatable(0.8f) }
  val logoAlpha = remember { Animatable(0f) }

  var titleCharCount by remember { mutableIntStateOf(0) }
  var subtitleCharCount by remember { mutableIntStateOf(0) }
  var showCursor by remember { mutableStateOf(true) }
  var typingDone by remember { mutableStateOf(false) }

  LaunchedEffect(Unit) {
    // Logo entrance
    launch {
      logoAlpha.animateTo(1f, animationSpec = tween(durationMillis = 360))
    }
    launch {
      logoScale.animateTo(
        1f,
        animationSpec = spring(
          dampingRatio = Spring.DampingRatioMediumBouncy,
          stiffness = Spring.StiffnessLow,
        ),
      )
    }

    // Cursor blink while typing
    val blinkJob =
      launch {
        while (true) {
          showCursor = !showCursor
          delay(360)
        }
      }

    delay(280)

    // Typewriter title
    for (i in 1..TITLE_TEXT.length) {
      titleCharCount = i
      delay(if (TITLE_TEXT[i - 1] == '\n') 120 else 32)
    }

    delay(180)

    // Typewriter subtitle
    for (i in 1..SUBTITLE_TEXT.length) {
      subtitleCharCount = i
      delay(22)
    }

    typingDone = true
    delay(850)
    blinkJob.cancel()
    onFinished()
  }

  AnimatedVisibility(
    visible = visible,
    exit = fadeOut(animationSpec = tween(durationMillis = 420)),
    modifier = modifier.fillMaxSize().testTag("splash_overlay"),
  ) {
    Box(
      modifier =
        Modifier.fillMaxSize()
          .background(
            Brush.verticalGradient(
              colors =
                listOf(
                  SplashNavy,
                  SplashNavy.copy(red = 0.03f, green = 0.14f, blue = 0.34f),
                )
            )
          ),
      contentAlignment = Alignment.Center,
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
      ) {
        // Golden rounded-square PUPR emblem matching reference image 1
        Surface(
          modifier =
            Modifier.size(116.dp)
              .scale(logoScale.value)
              .alpha(logoAlpha.value),
          shape = RoundedCornerShape(28.dp),
          color = SplashYellow,
          shadowElevation = 10.dp,
        ) {
          Box(
            modifier = Modifier.fillMaxSize().padding(14.dp),
            contentAlignment = Alignment.Center,
          ) {
            Image(
              painter = painterResource(id = R.drawable.pupr_logo),
              contentDescription = "Logo PUPR",
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(6.dp)),
            )
          }
        }

        Spacer(modifier = Modifier.height(32.dp))

        val visibleTitle = TITLE_TEXT.substring(0, titleCharCount)
        val titleWithCursor =
          if (!typingDone && titleCharCount < TITLE_TEXT.length && showCursor) {
            "$visibleTitle|"
          } else {
            visibleTitle
          }

        Text(
          text = titleWithCursor,
          color = Color.White,
          fontFamily = DisplayFontFamily,
          fontWeight = FontWeight.Bold,
          fontSize = 26.sp,
          lineHeight = 34.sp,
          textAlign = TextAlign.Center,
          minLines = 2,
          modifier = Modifier.fillMaxWidth().testTag("splash_title"),
        )

        Spacer(modifier = Modifier.height(14.dp))

        val visibleSubtitle = SUBTITLE_TEXT.substring(0, subtitleCharCount)
        val subtitleWithCursor =
          if (!typingDone && titleCharCount >= TITLE_TEXT.length && subtitleCharCount > 0 && showCursor) {
            "$visibleSubtitle|"
          } else {
            visibleSubtitle
          }

        Text(
          text = subtitleWithCursor,
          color = SplashYellow,
          fontFamily = BodyFontFamily,
          fontWeight = FontWeight.SemiBold,
          fontSize = 15.sp,
          lineHeight = 22.sp,
          textAlign = TextAlign.Center,
          modifier = Modifier.fillMaxWidth().testTag("splash_subtitle"),
        )
      }
    }
  }
}
