package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.DeveloperMode
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material.icons.rounded.LocationOff
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.SplashNavy
import com.example.ui.theme.SplashYellow
import com.example.util.IntegrityCategory
import com.example.util.SecurityViolation

@Composable
fun SecurityBlockedScreen(
  violations: List<SecurityViolation>,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val hasDevSettingViolation =
    violations.any {
      it.category == IntegrityCategory.DEVELOPER_OPTIONS ||
        it.category == IntegrityCategory.USB_DEBUGGING
    }

  Surface(
    modifier = modifier.fillMaxSize().testTag("security_blocked_screen"),
    color = SplashNavy,
  ) {
    Box(
      modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 32.dp),
      contentAlignment = Alignment.Center,
    ) {
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .widthIn(max = 520.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
      ) {
        Box(
          modifier =
            Modifier.size(84.dp)
              .clip(RoundedCornerShape(24.dp))
              .background(Color.White.copy(alpha = 0.12f)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Rounded.GppBad,
            contentDescription = "Keamanan perangkat",
            tint = SplashYellow,
            modifier = Modifier.size(48.dp),
          )
        }

        Spacer(modifier = Modifier.height(22.dp))

        Text(
          text = "Akses Aplikasi Ditolak",
          style = MaterialTheme.typography.headlineSmall,
          fontWeight = FontWeight.Bold,
          color = Color.White,
          textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
          text =
            "Perangkat Anda terdeteksi menggunakan pengaturan atau aplikasi yang tidak diizinkan. Aplikasi tidak dapat dibuka atau digunakan untuk login sampai pelanggaran berikut dinonaktifkan:",
          style = MaterialTheme.typography.bodyMedium,
          color = Color.White.copy(alpha = 0.88f),
          lineHeight = 21.sp,
          textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(20.dp))

        Surface(
          shape = RoundedCornerShape(18.dp),
          color = Color.White.copy(alpha = 0.09f),
          border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Text(
              text = "Pelanggaran Terdeteksi",
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
              color = SplashYellow,
            )

            violations.forEach { violation ->
              ViolationRow(violation = violation)
            }
          }
        }

        Spacer(modifier = Modifier.height(18.dp))

        Text(
          text =
            "Nonaktifkan fitur di atas atau hapus aplikasi Fake GPS melalui Pengaturan perangkat, lalu kembali ke aplikasi ini.",
          style = MaterialTheme.typography.bodySmall,
          color = Color.White.copy(alpha = 0.78f),
          textAlign = TextAlign.Center,
          lineHeight = 18.sp,
        )

        Spacer(modifier = Modifier.height(24.dp))

        Button(
          onClick = { openDeviceSettings(context, hasDevSettingViolation) },
          colors =
            ButtonDefaults.buttonColors(
              containerColor = SplashYellow,
              contentColor = SplashNavy,
            ),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().height(50.dp).testTag("security_open_settings_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Settings,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "Buka Pengaturan",
            fontWeight = FontWeight.Bold,
          )
        }

        Spacer(modifier = Modifier.height(10.dp))

        OutlinedButton(
          onClick = { context.findSecurityActivity()?.finishAffinity() },
          border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)),
          colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("security_exit_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.ExitToApp,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text("Keluar Aplikasi")
        }
      }
    }
  }
}

@Composable
private fun ViolationRow(violation: SecurityViolation) {
  val icon: ImageVector =
    when (violation.category) {
      IntegrityCategory.DEVELOPER_OPTIONS -> Icons.Rounded.DeveloperMode
      IntegrityCategory.USB_DEBUGGING -> Icons.Rounded.Usb
      IntegrityCategory.MOCK_LOCATION -> Icons.Rounded.LocationOff
      IntegrityCategory.FAKE_GPS_APP -> Icons.Rounded.Warning
    }

  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.Top,
  ) {
    Box(
      modifier =
        Modifier.size(36.dp)
          .clip(RoundedCornerShape(10.dp))
          .background(SplashYellow.copy(alpha = 0.16f)),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = SplashYellow,
        modifier = Modifier.size(20.dp),
      )
    }

    Spacer(modifier = Modifier.width(12.dp))

    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = violation.title,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.Bold,
        color = Color.White,
      )
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = violation.detail,
        style = MaterialTheme.typography.bodySmall,
        color = Color.White.copy(alpha = 0.80f),
        lineHeight = 17.sp,
      )
    }
  }
}

private fun openDeviceSettings(context: Context, openDeveloperSettings: Boolean) {
  val primaryIntent =
    Intent(
      if (openDeveloperSettings) {
        Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS
      } else {
        Settings.ACTION_SETTINGS
      }
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

  runCatching {
    context.startActivity(primaryIntent)
  }.onFailure {
    runCatching {
      context.startActivity(
        Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      )
    }
  }
}

private tailrec fun Context.findSecurityActivity(): Activity? =
  when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findSecurityActivity()
    else -> null
  }
