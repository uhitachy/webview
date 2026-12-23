package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.PermissionRequest
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.example.R
import com.example.model.PermissionSnapshot
import com.example.model.UrlValidator
import com.example.model.WebApkConfig
import com.example.ui.PortalUiState
import com.example.ui.components.PortalSettingsSheet
import com.example.util.DiagnosticHtml
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PortalWebViewScreen(
  config: WebApkConfig,
  state: PortalUiState,
  permissions: PermissionSnapshot,
  onPermissionsChanged: () -> Unit,
  onPageMetaChanged: (title: String?, host: String?) -> Unit,
  onOpenHomeSite: () -> Unit,
  onOpenDiagnostic: () -> Unit,
  onReload: () -> Unit,
  onClearCache: () -> Unit,
  onDismissBanner: () -> Unit,
  onToggleCamera: (Boolean) -> Unit,
  onToggleGps: (Boolean) -> Unit,
  onToggleDesktopUa: (Boolean) -> Unit,
  onToggleZoomControls: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current

  var webViewRef by remember { mutableStateOf<WebView?>(null) }
  var progress by remember { mutableIntStateOf(0) }
  var canGoBack by remember { mutableStateOf(false) }
  var pageError by remember { mutableStateOf<String?>(null) }
  var showSettingsSheet by remember { mutableStateOf(false) }

  // Pending WebView permission callbacks
  var pendingPermissionRequest by remember { mutableStateOf<PermissionRequest?>(null) }
  var pendingGeoOrigin by remember { mutableStateOf<String?>(null) }
  var pendingGeoCallback by remember { mutableStateOf<GeolocationPermissions.Callback?>(null) }
  var pendingFileCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
  var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
  var showFileChooserSheet by remember { mutableStateOf(false) }
  var waitingCameraPermissionForCapture by remember { mutableStateOf(false) }

  val currentConfig by rememberUpdatedState(config)
  val currentOnMeta by rememberUpdatedState(onPageMetaChanged)

  val deliverFileResult: (Array<Uri>?) -> Unit = { uris ->
    pendingFileCallback?.onReceiveValue(uris)
    pendingFileCallback = null
  }

  val takePictureLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
      val uri = pendingCameraUri
      pendingCameraUri = null
      if (success && uri != null) {
        deliverFileResult(arrayOf(uri))
      } else {
        deliverFileResult(null)
      }
    }

  val launchCameraCapture: () -> Unit = {
    runCatching {
      val dir = File(context.cacheDir, "camera_captures").apply { mkdirs() }
      val file = File(dir, "capture_${System.currentTimeMillis()}.jpg")
      val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
      pendingCameraUri = uri
      takePictureLauncher.launch(uri)
    }.onFailure {
      pendingCameraUri = null
      deliverFileResult(null)
    }
  }

  val photoPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      deliverFileResult(if (uri != null) arrayOf(uri) else null)
    }

  val documentPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
      deliverFileResult(if (uri != null) arrayOf(uri) else null)
    }

  val runtimePermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
      onPermissionsChanged()

      val cameraGranted =
        results[Manifest.permission.CAMERA] == true ||
          hasPermission(context, Manifest.permission.CAMERA)
      val locationGranted =
        results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
          results[Manifest.permission.ACCESS_COARSE_LOCATION] == true ||
          hasPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ||
          hasPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)

      pendingPermissionRequest?.let { req ->
        if (cameraGranted && req.resources.contains(PermissionRequest.RESOURCE_VIDEO_CAPTURE)) {
          req.grant(arrayOf(PermissionRequest.RESOURCE_VIDEO_CAPTURE))
        } else {
          req.deny()
        }
        pendingPermissionRequest = null
      }

      val geoCallback = pendingGeoCallback
      val geoOrigin = pendingGeoOrigin
      if (geoCallback != null && geoOrigin != null) {
        geoCallback.invoke(geoOrigin, locationGranted, false)
        pendingGeoCallback = null
        pendingGeoOrigin = null
      }

      if (waitingCameraPermissionForCapture) {
        waitingCameraPermissionForCapture = false
        if (cameraGranted) launchCameraCapture() else deliverFileResult(null)
      }
    }

  BackHandler(enabled = canGoBack || state.isDiagnosticMode) {
    val wv = webViewRef
    if (wv != null && wv.canGoBack()) {
      wv.goBack()
    } else if (state.isDiagnosticMode) {
      onOpenHomeSite()
    }
  }

  LaunchedEffect(state.clearCacheNonce) {
    if (state.clearCacheNonce > 0) {
      webViewRef?.clearCache(true)
    }
  }

  Column(modifier = modifier.fillMaxSize()) {
    // Sleek minimal native app bar
    Surface(
      color = MaterialTheme.colorScheme.surface,
      tonalElevation = 1.dp,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
      Column(modifier = Modifier.fillMaxWidth()) {
        Row(
          modifier = Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          if (canGoBack || state.isDiagnosticMode) {
            IconButton(
              onClick = {
                val wv = webViewRef
                if (wv != null && wv.canGoBack()) {
                  wv.goBack()
                } else if (state.isDiagnosticMode) {
                  onOpenHomeSite()
                }
              },
              modifier = Modifier.testTag("portal_back_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.cd_back),
                modifier = Modifier.size(22.dp),
              )
            }
          } else {
            Spacer(modifier = Modifier.width(12.dp))
          }

          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = state.pageTitle,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(12.dp),
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text(
                text = state.currentHost,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }

          IconButton(
            onClick = {
              pageError = null
              if (state.isDiagnosticMode) onReload() else webViewRef?.reload()
            },
            modifier = Modifier.testTag("portal_reload_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Refresh,
              contentDescription = stringResource(R.string.cd_reload),
              modifier = Modifier.size(21.dp),
            )
          }

          IconButton(
            onClick = { showSettingsSheet = true },
            modifier = Modifier.testTag("portal_settings_button"),
          ) {
            Box {
              Icon(
                imageVector = Icons.Rounded.Tune,
                contentDescription = stringResource(R.string.cd_open_settings),
                modifier = Modifier.size(21.dp),
              )
              if (!permissions.allReady) {
                Box(
                  modifier =
                    Modifier.size(8.dp)
                      .align(Alignment.TopEnd)
                      .offset(x = 2.dp, y = (-2).dp)
                      .clip(CircleShape)
                      .background(MaterialTheme.colorScheme.tertiary)
                )
              }
            }
          }
        }

        if (progress in 1..99) {
          LinearProgressIndicator(
            progress = { progress / 100f },
            modifier = Modifier.fillMaxWidth().height(3.dp),
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }
    }

    // Discreet, dismissible permission banner until Camera & GPS are granted
    AnimatedVisibility(visible = !permissions.allReady && !state.permissionBannerDismissed) {
      Surface(
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.Rounded.Shield,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "Aktifkan izin Kamera & GPS agar semua fitur web berjalan.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.weight(1f),
          )
          Spacer(modifier = Modifier.width(6.dp))
          FilledTonalButton(
            onClick = {
              runtimePermissionLauncher.launch(
                arrayOf(
                  Manifest.permission.CAMERA,
                  Manifest.permission.ACCESS_FINE_LOCATION,
                  Manifest.permission.ACCESS_COARSE_LOCATION,
                )
              )
            },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.height(48.dp).testTag("banner_grant_permissions"),
          ) {
            Text("Izinkan", style = MaterialTheme.typography.labelMedium)
          }
          IconButton(
            onClick = onDismissBanner,
            modifier = Modifier.testTag("banner_dismiss_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = "Tutup",
              tint = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.size(16.dp),
            )
          }
        }
      }
    }

    // Main WebView canvas
    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
      AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
          buildPortalWebView(
            context = ctx,
            config = currentConfig,
            onProgressChanged = { progress = it },
            onCanGoBackChanged = { canGoBack = it },
            onPageMeta = { title, host -> currentOnMeta(title, host) },
            onPageError = { msg -> pageError = msg },
            onClearError = { pageError = null },
            onRequestCamera = { req ->
              if (!currentConfig.cameraEnabled) {
                req.deny()
              } else if (hasPermission(ctx, Manifest.permission.CAMERA)) {
                req.grant(arrayOf(PermissionRequest.RESOURCE_VIDEO_CAPTURE))
              } else {
                pendingPermissionRequest?.deny()
                pendingPermissionRequest = req
                runtimePermissionLauncher.launch(arrayOf(Manifest.permission.CAMERA))
              }
            },
            onRequestLocation = { origin, cb ->
              if (!currentConfig.gpsEnabled) {
                cb.invoke(origin, false, false)
              } else if (
                hasPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) ||
                  hasPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION)
              ) {
                cb.invoke(origin, true, false)
              } else {
                pendingGeoCallback?.invoke(pendingGeoOrigin.orEmpty(), false, false)
                pendingGeoOrigin = origin
                pendingGeoCallback = cb
                runtimePermissionLauncher.launch(
                  arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                  )
                )
              }
            },
            onShowFileChooser = { cb ->
              pendingFileCallback?.onReceiveValue(null)
              pendingFileCallback = cb
              showFileChooserSheet = true
            },
          ).also { webViewRef = it }
        },
        update = { wv ->
          configurePortalSettings(wv, config)
        },
      )

      LaunchedEffect(webViewRef, state.activeUrl, state.isDiagnosticMode, state.reloadNonce) {
        val wv = webViewRef ?: return@LaunchedEffect
        pageError = null
        if (state.isDiagnosticMode) {
          wv.loadDataWithBaseURL(
            UrlValidator.DIAGNOSTIC_ORIGIN,
            DiagnosticHtml.buildHtml(),
            "text/html",
            "UTF-8",
            null,
          )
        } else {
          wv.loadUrl(state.activeUrl)
        }
      }

      DisposableEffect(Unit) {
        onDispose {
          pendingPermissionRequest?.deny()
          pendingPermissionRequest = null
          pendingGeoCallback?.invoke(pendingGeoOrigin.orEmpty(), false, false)
          pendingGeoCallback = null
          pendingGeoOrigin = null
          pendingFileCallback?.onReceiveValue(null)
          pendingFileCallback = null
          webViewRef?.apply {
            stopLoading()
            destroy()
          }
          webViewRef = null
        }
      }

      if (pageError != null) {
        Surface(
          modifier = Modifier.fillMaxSize(),
          color = MaterialTheme.colorScheme.background,
        ) {
          Column(
            modifier = Modifier.fillMaxSize().padding(28.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Icon(
              imageVector = Icons.Rounded.CloudOff,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(56.dp),
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
              text = "Koneksi ke Website Terputus",
              style = MaterialTheme.typography.titleLarge,
              textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = pageError.orEmpty(),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Button(
                onClick = {
                  pageError = null
                  onReload()
                },
                modifier = Modifier.height(48.dp).testTag("portal_retry_button"),
                shape = RoundedCornerShape(12.dp),
              ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Muat Ulang")
              }
              OutlinedButton(
                onClick = {
                  pageError = null
                  onOpenHomeSite()
                },
                modifier = Modifier.height(48.dp).testTag("portal_error_home_button"),
                shape = RoundedCornerShape(12.dp),
              ) {
                Icon(Icons.Rounded.Home, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Beranda")
              }
            }
          }
        }
      }
    }
  }

  if (showFileChooserSheet) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
      onDismissRequest = {
        showFileChooserSheet = false
        deliverFileResult(null)
      },
      sheetState = sheetState,
    ) {
      Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
        Text(
          text = "Pilih Sumber File",
          style = MaterialTheme.typography.titleLarge,
          modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        )
        ListItem(
          headlineContent = { Text("Ambil Foto dengan Kamera") },
          supportingContent = { Text("Gunakan kamera perangkat secara langsung") },
          leadingContent = {
            Icon(Icons.Rounded.CameraAlt, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
          },
          modifier =
            Modifier.clickable {
                showFileChooserSheet = false
                if (hasPermission(context, Manifest.permission.CAMERA)) {
                  launchCameraCapture()
                } else {
                  waitingCameraPermissionForCapture = true
                  runtimePermissionLauncher.launch(arrayOf(Manifest.permission.CAMERA))
                }
              }
              .testTag("portal_chooser_camera"),
        )
        ListItem(
          headlineContent = { Text("Pilih Foto / Video (Galeri)") },
          supportingContent = { Text("Android Photo Picker tanpa izin penyimpanan") },
          leadingContent = {
            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
          },
          modifier =
            Modifier.clickable {
                showFileChooserSheet = false
                photoPickerLauncher.launch(
                  PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                )
              }
              .testTag("portal_chooser_gallery"),
        )
        ListItem(
          headlineContent = { Text("Pilih Dokumen Lain") },
          supportingContent = { Text("PDF atau file lain dari perangkat") },
          leadingContent = {
            Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
          },
          modifier =
            Modifier.clickable {
                showFileChooserSheet = false
                documentPickerLauncher.launch("*/*")
              }
              .testTag("portal_chooser_document"),
        )
      }
    }
  }

  if (showSettingsSheet) {
    PortalSettingsSheet(
      config = config,
      permissions = permissions,
      isDiagnosticMode = state.isDiagnosticMode,
      onDismiss = { showSettingsSheet = false },
      onRequestPermissions = {
        runtimePermissionLauncher.launch(
          arrayOf(
            Manifest.permission.CAMERA,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
          )
        )
      },
      onOpenHomeSite = onOpenHomeSite,
      onOpenDiagnostic = onOpenDiagnostic,
      onClearCache = onClearCache,
      onToggleCamera = onToggleCamera,
      onToggleGps = onToggleGps,
      onToggleDesktopUa = onToggleDesktopUa,
      onToggleZoomControls = onToggleZoomControls,
    )
  }
}

@SuppressLint("SetJavaScriptEnabled")
private fun buildPortalWebView(
  context: Context,
  config: WebApkConfig,
  onProgressChanged: (Int) -> Unit,
  onCanGoBackChanged: (Boolean) -> Unit,
  onPageMeta: (String?, String?) -> Unit,
  onPageError: (String) -> Unit,
  onClearError: () -> Unit,
  onRequestCamera: (PermissionRequest) -> Unit,
  onRequestLocation: (String, GeolocationPermissions.Callback) -> Unit,
  onShowFileChooser: (ValueCallback<Array<Uri>>) -> Unit,
): WebView {
  if (BuildConfig.DEBUG) {
    WebView.setWebContentsDebuggingEnabled(true)
  }

  return WebView(context).apply {
    layoutParams =
      ViewGroup.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.MATCH_PARENT,
      )

    CookieManager.getInstance().setAcceptCookie(true)
    CookieManager.getInstance().setAcceptThirdPartyCookies(this, false)

    configurePortalSettings(this, config)

    webViewClient =
      object : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
          val uri = request?.url ?: return true
          val scheme = uri.scheme?.lowercase() ?: return true
          if (scheme == "https") {
            return false
          }
          if (UrlValidator.isAllowedExternalScheme(uri) || scheme == "whatsapp") {
            runCatching {
              context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
          }
          return true
        }

        override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
          super.onPageStarted(view, url, favicon)
          onClearError()
          onCanGoBackChanged(view?.canGoBack() == true)
          val host = runCatching { Uri.parse(url).host }.getOrNull()
          onPageMeta(view?.title, host)
        }

        override fun onPageFinished(view: WebView?, url: String?) {
          super.onPageFinished(view, url)
          onCanGoBackChanged(view?.canGoBack() == true)
          val host = runCatching { Uri.parse(url).host }.getOrNull()
          onPageMeta(view?.title, host)
        }

        override fun onReceivedError(
          view: WebView?,
          request: WebResourceRequest?,
          error: WebResourceError?,
        ) {
          super.onReceivedError(view, request, error)
          if (request?.isForMainFrame == true) {
            onPageError(
              error?.description?.toString()
                ?: "Pastikan koneksi internet aktif dan coba muat ulang."
            )
          }
        }
      }

    webChromeClient =
      object : WebChromeClient() {
        override fun onProgressChanged(view: WebView?, newProgress: Int) {
          onProgressChanged(newProgress)
        }

        override fun onReceivedTitle(view: WebView?, title: String?) {
          super.onReceivedTitle(view, title)
          val host = runCatching { Uri.parse(view?.url).host }.getOrNull()
          onPageMeta(title, host)
        }

        override fun onPermissionRequest(request: PermissionRequest?) {
          val req = request ?: return
          val origin = req.origin
          val isSafeOrigin =
            origin != null &&
              (origin.scheme.equals("https", ignoreCase = true) ||
                origin.toString().startsWith(UrlValidator.DIAGNOSTIC_ORIGIN))
          val wantsVideo = req.resources.contains(PermissionRequest.RESOURCE_VIDEO_CAPTURE)

          if (!isSafeOrigin || !wantsVideo) {
            req.deny()
            return
          }
          onRequestCamera(req)
        }

        override fun onGeolocationPermissionsShowPrompt(
          origin: String?,
          callback: GeolocationPermissions.Callback?,
        ) {
          val safeOrigin = origin ?: return
          val cb = callback ?: return
          val isSafeOrigin =
            safeOrigin.startsWith("https://", ignoreCase = true) ||
              safeOrigin.startsWith(UrlValidator.DIAGNOSTIC_ORIGIN, ignoreCase = true)

          if (!isSafeOrigin) {
            cb.invoke(safeOrigin, false, false)
            return
          }
          onRequestLocation(safeOrigin, cb)
        }

        override fun onShowFileChooser(
          webView: WebView?,
          filePathCallback: ValueCallback<Array<Uri>>?,
          fileChooserParams: FileChooserParams?,
        ): Boolean {
          val cb = filePathCallback ?: return false
          onShowFileChooser(cb)
          return true
        }
      }
  }
}

@SuppressLint("SetJavaScriptEnabled")
private fun configurePortalSettings(webView: WebView, config: WebApkConfig) {
  val defaultUa = WebSettings.getDefaultUserAgent(webView.context)
  webView.settings.apply {
    javaScriptEnabled = config.javaScriptEnabled
    domStorageEnabled = config.domStorageEnabled
    setGeolocationEnabled(config.gpsEnabled)
    mediaPlaybackRequiresUserGesture = false
    loadWithOverviewMode = true
    useWideViewPort = true
    builtInZoomControls = config.zoomControlsEnabled
    displayZoomControls = false
    setSupportZoom(config.zoomControlsEnabled)
    allowFileAccess = false
    allowContentAccess = false
    mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
    userAgentString =
      if (config.desktopUserAgent) {
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
      } else {
        defaultUa
      }
  }
}

fun hasPermission(context: Context, permission: String): Boolean {
  return androidx.core.content.ContextCompat.checkSelfPermission(context, permission) ==
    android.content.pm.PackageManager.PERMISSION_GRANTED
}
