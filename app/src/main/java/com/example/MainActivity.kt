package com.example

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.PermissionSnapshot
import com.example.ui.WebApkViewModel
import com.example.ui.components.PuprSplashOverlay
import com.example.ui.components.SecurityBlockedScreen
import com.example.ui.screens.PortalWebViewScreen
import com.example.ui.screens.hasPermission
import com.example.ui.theme.SplashNavy
import com.example.ui.theme.WebApkGuideTheme
import com.example.util.DeviceIntegrityChecker

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      WebApkGuideTheme {
        SoppengTengahApp()
      }
    }
  }
}

@Composable
private fun SoppengTengahApp(viewModel: WebApkViewModel = viewModel()) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current

  val config by viewModel.config.collectAsStateWithLifecycle()
  val portalState by viewModel.portalState.collectAsStateWithLifecycle()
  val permissionSnapshot by viewModel.permissionSnapshot.collectAsStateWithLifecycle()
  var showSplash by rememberSaveable { mutableStateOf(true) }
  var isOffline by rememberSaveable { mutableStateOf(false) }
  var securityViolations by remember { mutableStateOf(DeviceIntegrityChecker.check(context)) }
  val hasLocationPermission =
    permissionSnapshot.fineLocationGranted || permissionSnapshot.coarseLocationGranted

  val refreshPermissions: () -> Unit = {
    viewModel.updatePermissionSnapshot(
      PermissionSnapshot(
        cameraGranted = hasPermission(context, Manifest.permission.CAMERA),
        fineLocationGranted = hasPermission(context, Manifest.permission.ACCESS_FINE_LOCATION),
        coarseLocationGranted = hasPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION),
      )
    )
  }

  LaunchedEffect(Unit) {
    refreshPermissions()
    securityViolations = DeviceIntegrityChecker.check(context)
  }

  LaunchedEffect(context, hasLocationPermission) {
    DeviceIntegrityChecker.observeViolations(context, hasLocationPermission).collect { list ->
      securityViolations = list
    }
  }

  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        refreshPermissions()
        securityViolations = DeviceIntegrityChecker.check(context)
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val isSecurityBlocked = securityViolations.isNotEmpty()

  Box(modifier = Modifier.fillMaxSize()) {
    Scaffold(
      modifier = Modifier.fillMaxSize(),
      containerColor =
        if (isOffline || isSecurityBlocked) SplashNavy else MaterialTheme.colorScheme.background,
      contentWindowInsets = WindowInsets.safeDrawing,
    ) { innerPadding ->
      if (isSecurityBlocked) {
        SecurityBlockedScreen(
          violations = securityViolations,
          modifier = Modifier.padding(innerPadding),
        )
      } else {
        PortalWebViewScreen(
          config = config,
          state = portalState,
          permissions = permissionSnapshot,
          onPermissionsChanged = refreshPermissions,
          onPageMetaChanged = viewModel::updatePageMeta,
          onOpenHomeSite = viewModel::openHomeSite,
          onOpenDiagnostic = viewModel::openDiagnosticPage,
          onReload = viewModel::triggerReload,
          onClearCache = viewModel::clearCacheAndReload,
          onDismissBanner = viewModel::dismissPermissionBanner,
          onToggleCamera = viewModel::setCameraEnabled,
          onToggleGps = viewModel::setGpsEnabled,
          onToggleDesktopUa = viewModel::setDesktopUserAgent,
          onToggleZoomControls = viewModel::setZoomControlsEnabled,
          waitForSplash = showSplash,
          onOfflineChanged = { offline -> isOffline = offline },
          modifier = Modifier.padding(innerPadding),
        )
      }
    }

    PuprSplashOverlay(
      visible = showSplash,
      onFinished = { showSplash = false },
    )
  }
}
