package com.example.ui.components

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.PermissionSnapshot
import com.example.model.UrlValidator
import com.example.model.WebApkConfig

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PortalSettingsSheet(
  config: WebApkConfig,
  permissions: PermissionSnapshot,
  isDiagnosticMode: Boolean,
  onDismiss: () -> Unit,
  onRequestPermissions: () -> Unit,
  onOpenHomeSite: () -> Unit,
  onOpenDiagnostic: () -> Unit,
  onClearCache: () -> Unit,
  onToggleCamera: (Boolean) -> Unit,
  onToggleGps: (Boolean) -> Unit,
  onToggleDesktopUa: (Boolean) -> Unit,
  onToggleZoomControls: (Boolean) -> Unit,
) {
  val context = LocalContext.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = "Izin & Pengaturan",
          style = MaterialTheme.typography.headlineSmall,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Rounded.Lock,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(14.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = config.targetUrl.ifBlank { UrlValidator.DEFAULT_SITE_URL },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      PermissionStatusRow(
        icon = Icons.Rounded.CameraAlt,
        title = "Kamera",
        subtitle = "WebRTC & unggah foto dari kamera",
        granted = permissions.cameraGranted,
      )
      PermissionStatusRow(
        icon = Icons.Rounded.GpsFixed,
        title = "Lokasi GPS Presisi",
        subtitle = "Koordinat akurat untuk form & peta",
        granted = permissions.fineLocationGranted,
      )
      PermissionStatusRow(
        icon = Icons.Rounded.LocationOn,
        title = "Lokasi Perkiraan",
        subtitle = "Lokasi cadangan berbasis jaringan",
        granted = permissions.coarseLocationGranted,
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Button(
          onClick = onRequestPermissions,
          modifier = Modifier.weight(1f).height(48.dp).testTag("sheet_request_permissions"),
          shape = RoundedCornerShape(12.dp),
        ) {
          Text("Minta Izin")
        }
        OutlinedButton(
          onClick = {
            val intent =
              Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.packageName, null),
              )
            runCatching { context.startActivity(intent) }
          },
          modifier = Modifier.weight(1f).height(48.dp).testTag("sheet_system_settings"),
          shape = RoundedCornerShape(12.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Settings,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text("Sistem")
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

      // Quick actions
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        FilledTonalButton(
          onClick = {
            onDismiss()
            if (isDiagnosticMode) onOpenHomeSite() else onOpenDiagnostic()
          },
          modifier = Modifier.weight(1f).height(48.dp).testTag("sheet_toggle_diagnostic"),
          shape = RoundedCornerShape(12.dp),
        ) {
          Icon(
            imageVector = if (isDiagnosticMode) Icons.Rounded.Home else Icons.Rounded.Science,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(if (isDiagnosticMode) "Ke Website" else "Uji Hardware")
        }

        OutlinedButton(
          onClick = {
            onDismiss()
            onClearCache()
          },
          modifier = Modifier.weight(1f).height(48.dp).testTag("sheet_clear_cache"),
          shape = RoundedCornerShape(12.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.CleaningServices,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text("Bersihkan Cache")
        }
      }

      Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          SheetSwitchRow(
            icon = Icons.Rounded.CameraAlt,
            label = "Aktifkan Kamera WebView",
            checked = config.cameraEnabled,
            onCheckedChange = onToggleCamera,
            testTag = "sheet_toggle_camera",
          )
          SheetSwitchRow(
            icon = Icons.Rounded.LocationOn,
            label = "Aktifkan Lokasi GPS",
            checked = config.gpsEnabled,
            onCheckedChange = onToggleGps,
            testTag = "sheet_toggle_gps",
          )
          SheetSwitchRow(
            icon = Icons.Rounded.DesktopWindows,
            label = "Mode Desktop",
            checked = config.desktopUserAgent,
            onCheckedChange = onToggleDesktopUa,
            testTag = "sheet_toggle_desktop",
          )
          SheetSwitchRow(
            icon = Icons.Rounded.ZoomIn,
            label = "Kontrol Zoom Pinch",
            checked = config.zoomControlsEnabled,
            onCheckedChange = onToggleZoomControls,
            testTag = "sheet_toggle_zoom",
          )
        }
      }
    }
  }
}

@Composable
private fun SheetSwitchRow(
  icon: ImageVector,
  label: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  testTag: String,
) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(18.dp),
      )
      Spacer(modifier = Modifier.width(10.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.Medium,
      )
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      modifier = Modifier.testTag(testTag),
    )
  }
}
