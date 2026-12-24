package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val BannerGradientStart = Color(0xFF0D2C6F)
private val BannerGradientEnd = Color(0xFF1F95F0)

@Composable
fun OfflineToastBanner(
  visible: Boolean,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  AnimatedVisibility(
    visible = visible,
    enter = slideInVertically(initialOffsetY = { -it / 2 }) + fadeIn(),
    exit = slideOutVertically(targetOffsetY = { -it / 2 }) + fadeOut(),
    modifier = modifier,
  ) {
    Surface(
      shape = RoundedCornerShape(22.dp),
      shadowElevation = 10.dp,
      color = Color.Transparent,
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).testTag("offline_toast_banner"),
    ) {
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .background(
              Brush.horizontalGradient(
                colors = listOf(BannerGradientStart, BannerGradientEnd)
              )
            )
            .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          modifier =
            Modifier.size(44.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(Color.White.copy(alpha = 0.16f)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Rounded.Warning,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(24.dp),
          )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Text(
          text = "Server belum dapat dihubungi.\nPeriksa internet, lalu coba lagi.",
          style = MaterialTheme.typography.bodyMedium,
          color = Color.White,
          fontWeight = FontWeight.Bold,
          lineHeight = 20.sp,
          fontSize = 14.sp,
          modifier = Modifier.weight(1f),
        )

        IconButton(
          onClick = onDismiss,
          modifier = Modifier.testTag("offline_banner_close"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = "Tutup notifikasi",
            tint = Color.White.copy(alpha = 0.92f),
            modifier = Modifier.size(22.dp),
          )
        }
      }
    }
  }
}
