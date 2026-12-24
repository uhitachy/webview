package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.view.MotionEvent
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.os.Build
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
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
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
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlin.math.abs
import kotlinx.coroutines.delay
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.BuildConfig
import com.example.R
import com.example.model.PermissionSnapshot
import com.example.model.UrlValidator
import com.example.model.WebApkConfig
import com.example.ui.PortalUiState
import com.example.ui.components.OfflineToastBanner
import com.example.ui.components.PortalSettingsSheet
import com.example.ui.theme.SplashNavy
import com.example.ui.theme.SplashYellow
import com.example.util.DiagnosticHtml
import com.example.util.NetworkMonitor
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
  waitForSplash: Boolean = false,
  onOfflineChanged: (Boolean) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current

  var webViewRef by remember { mutableStateOf<WebView?>(null) }
  var progress by remember { mutableIntStateOf(0) }
  var canGoBack by remember { mutableStateOf(false) }
  var pageError by remember { mutableStateOf<String?>(null) }
  var webViewGeneration by remember { mutableIntStateOf(0) }
  var crashRecoveryCount by remember { mutableIntStateOf(0) }
  var lastLoadedUrl by remember { mutableStateOf<String?>(null) }
  var lastAppliedConfig by remember { mutableStateOf<WebApkConfig?>(null) }

  // Network & pull-to-refresh state
  val density = LocalDensity.current
  val triggerPullPx = with(density) { 88.dp.toPx() }
  val maxPullPx = with(density) { 132.dp.toPx() }
  val touchSlopPx = with(density) { 20.dp.toPx() }
  val topEdgeZonePx = with(density) { 120.dp.toPx() }
  var isNetworkOnline by remember { mutableStateOf(NetworkMonitor.isOnline(context)) }
  var offlineBannerDismissed by remember { mutableStateOf(false) }
  var offlineBannerTriggerCount by remember { mutableIntStateOf(0) }
  var isRefreshing by remember { mutableStateOf(false) }
  var pullOffsetPx by remember { mutableFloatStateOf(0f) }

  // Pending WebView permission callbacks
  var pendingPermissionRequest by remember { mutableStateOf<PermissionRequest?>(null) }
  var pendingGeoOrigin by remember { mutableStateOf<String?>(null) }
  var pendingGeoCallback by remember { mutableStateOf<GeolocationPermissions.Callback?>(null) }
  var pendingFileCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
  var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
  var waitingCameraPermissionForCapture by remember { mutableStateOf(false) }

  val currentConfig by rememberUpdatedState(config)
  val currentOnMeta by rememberUpdatedState(onPageMetaChanged)
  val currentIsRefreshing by rememberUpdatedState(isRefreshing)

  val performRefresh: () -> Unit = {
    val onlineNow = NetworkMonitor.isOnline(context)
    isNetworkOnline = onlineNow
    if (!onlineNow) {
      isRefreshing = false
      pullOffsetPx = 0f
      offlineBannerDismissed = false
      offlineBannerTriggerCount += 1
    } else {
      isRefreshing = true
      pageError = null
      val wv = webViewRef
      if (wv != null) {
        wv.reload()
      } else {
        webViewGeneration += 1
      }
    }
  }
  val currentPerformRefresh by rememberUpdatedState(performRefresh)
  val showOfflineBanner =
    !waitForSplash && pageError == null && !isNetworkOnline && !offlineBannerDismissed

  LaunchedEffect(context) {
    var wasOnline = isNetworkOnline
    NetworkMonitor.observeOnlineStatus(context).collect { online ->
      if (!online && wasOnline) {
        offlineBannerDismissed = false
        offlineBannerTriggerCount += 1
      }
      isNetworkOnline = online
      wasOnline = online
    }
  }

  LaunchedEffect(showOfflineBanner, offlineBannerTriggerCount) {
    if (showOfflineBanner) {
      delay(2_000L)
      offlineBannerDismissed = true
    }
  }

  LaunchedEffect(isRefreshing) {
    if (isRefreshing) {
      delay(6_000L)
      isRefreshing = false
    }
  }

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

  var didPromptOnLaunch by rememberSaveable { mutableStateOf(false) }
  LaunchedEffect(waitForSplash) {
    if (!waitForSplash && !didPromptOnLaunch) {
      didPromptOnLaunch = true
      val missing =
        buildList {
          if (!hasPermission(context, Manifest.permission.CAMERA)) {
            add(Manifest.permission.CAMERA)
          }
          if (!hasPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)) {
            add(Manifest.permission.ACCESS_FINE_LOCATION)
          }
          if (!hasPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)) {
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
          }
        }
      if (missing.isNotEmpty()) {
        runtimePermissionLauncher.launch(missing.toTypedArray())
      }
    }
  }

  DisposableEffect(lifecycleOwner, webViewRef) {
    val observer = LifecycleEventObserver { _, event ->
      val wv = webViewRef ?: return@LifecycleEventObserver
      when (event) {
        Lifecycle.Event.ON_PAUSE -> runCatching { wv.onPause() }
        Lifecycle.Event.ON_RESUME -> runCatching { wv.onResume() }
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  Box(modifier = modifier.fillMaxSize()) {
    // Full-screen WebView canvas
    Box(modifier = Modifier.fillMaxSize()) {
      key(webViewGeneration) {
        AndroidView(
          modifier = Modifier.fillMaxSize(),
          factory = { ctx ->
            lastAppliedConfig = currentConfig
            buildPortalWebView(
              context = ctx,
              config = currentConfig,
              onProgressChanged = { progress = it },
              onCanGoBackChanged = { canGoBack = it },
              onPageMeta = { title, host -> currentOnMeta(title, host) },
              onUrlVisited = { url -> lastLoadedUrl = url },
              onPageFinished = { isRefreshing = false },
              onPageError = { msg ->
                isRefreshing = false
                pageError = msg
              },
              onClearError = { pageError = null },
              touchSlopPx = touchSlopPx,
              topEdgeZonePx = topEdgeZonePx,
              triggerPullPx = triggerPullPx,
              maxPullPx = maxPullPx,
              isRefreshingProvider = { currentIsRefreshing },
              onPullOffsetChanged = { pullOffsetPx = it },
              onRefreshTriggered = { currentPerformRefresh() },
              onRendererGone = { deadView ->
                runCatching {
                  (deadView.parent as? ViewGroup)?.removeView(deadView)
                  deadView.stopLoading()
                  deadView.webChromeClient = null
                  deadView.removeAllViews()
                  deadView.destroy()
                }
                if (webViewRef === deadView) {
                  webViewRef = null
                }
                pendingPermissionRequest?.deny()
                pendingPermissionRequest = null
                pendingGeoCallback?.invoke(pendingGeoOrigin.orEmpty(), false, false)
                pendingGeoCallback = null
                pendingGeoOrigin = null
                if (crashRecoveryCount < 3) {
                  crashRecoveryCount += 1
                  webViewGeneration += 1
                } else {
                  pageError = "Layanan tampilan web berhenti tak terduga. Ketuk Muat Ulang untuk memulihkan."
                }
              },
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
                if (hasPermission(ctx, Manifest.permission.CAMERA)) {
                  launchCameraCapture()
                } else {
                  waitingCameraPermissionForCapture = true
                  runtimePermissionLauncher.launch(arrayOf(Manifest.permission.CAMERA))
                }
              },
            ).also { webViewRef = it }
          },
          update = { wv ->
            if (lastAppliedConfig != config) {
              lastAppliedConfig = config
              configurePortalSettings(wv, config)
            }
          },
        )
      }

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
          val urlToLoad = lastLoadedUrl?.takeIf { webViewGeneration > 0 && it.startsWith("https://") }
            ?: state.activeUrl
          wv.loadUrl(urlToLoad)
        }
      }

      DisposableEffect(webViewGeneration) {
        onDispose {
          pendingPermissionRequest?.deny()
          pendingPermissionRequest = null
          pendingGeoCallback?.invoke(pendingGeoOrigin.orEmpty(), false, false)
          pendingGeoCallback = null
          pendingGeoOrigin = null
          pendingFileCallback?.onReceiveValue(null)
          pendingFileCallback = null
          webViewRef?.let { wv ->
            runCatching {
              wv.stopLoading()
              wv.webChromeClient = null
              wv.removeAllViews()
              wv.destroy()
            }
          }
          webViewRef = null
        }
      }

      LaunchedEffect(pageError) {
        onOfflineChanged(pageError != null)
      }

      if (pageError != null) {
        Surface(
          modifier = Modifier.fillMaxSize(),
          color = SplashNavy,
        ) {
          Column(
            modifier = Modifier.fillMaxSize().padding(28.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Icon(
              imageVector = Icons.Rounded.CloudOff,
              contentDescription = null,
              tint = Color.White.copy(alpha = 0.92f),
              modifier = Modifier.size(56.dp),
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
              text = "Silahkan periksa koneksi internet anda",
              style = MaterialTheme.typography.titleMedium,
              color = Color.White,
              textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(22.dp))
            Button(
              onClick = {
                context.findActivity()?.finishAffinity()
              },
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = SplashYellow,
                  contentColor = SplashNavy,
                ),
              modifier = Modifier.height(48.dp).testTag("portal_exit_button"),
              shape = RoundedCornerShape(12.dp),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.ExitToApp,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text("Keluar")
            }
          }
        }
      }

      // Floating circular pull-to-refresh indicator (appears only when pulling or refreshing)
      val showPullIndicator = pageError == null && (isRefreshing || pullOffsetPx > 2f)
      val targetIndicatorY =
        if (isRefreshing) {
          with(density) { 24.dp.toPx() }
        } else {
          (pullOffsetPx - with(density) { 44.dp.toPx() }).coerceAtLeast(-with(density) { 52.dp.toPx() })
        }
      val animatedIndicatorY by animateFloatAsState(
        targetValue = if (showPullIndicator) targetIndicatorY else -with(density) { 64.dp.toPx() },
        label = "pull_indicator_y",
      )
      if (showPullIndicator) {
        Surface(
          shape = CircleShape,
          shadowElevation = 6.dp,
          color = Color.White,
          modifier =
            Modifier.align(Alignment.TopCenter)
              .graphicsLayer { translationY = animatedIndicatorY }
              .size(44.dp)
              .testTag("pull_to_refresh_indicator"),
        ) {
          Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            if (isRefreshing) {
              CircularProgressIndicator(
                color = SplashNavy,
                strokeWidth = 2.6.dp,
                modifier = Modifier.size(22.dp),
              )
            } else {
              CircularProgressIndicator(
                progress = { (pullOffsetPx / triggerPullPx).coerceIn(0f, 1f) },
                color = SplashNavy,
                trackColor = SplashNavy.copy(alpha = 0.14f),
                strokeWidth = 2.6.dp,
                modifier = Modifier.size(22.dp),
              )
            }
          }
        }
      }

      // Floating offline notification banner inside the app (auto-hides after 2s)
      OfflineToastBanner(
        visible = showOfflineBanner,
        onDismiss = { offlineBannerDismissed = true },
        modifier = Modifier.align(Alignment.TopCenter).padding(top = 12.dp),
      )
    }
  }
}

@SuppressLint("SetJavaScriptEnabled")
private fun buildPortalWebView(
  context: Context,
  config: WebApkConfig,
  onProgressChanged: (Int) -> Unit,
  onCanGoBackChanged: (Boolean) -> Unit,
  onPageMeta: (String?, String?) -> Unit,
  onUrlVisited: (String) -> Unit,
  onPageFinished: () -> Unit,
  onPageError: (String) -> Unit,
  onClearError: () -> Unit,
  touchSlopPx: Float,
  topEdgeZonePx: Float,
  triggerPullPx: Float,
  maxPullPx: Float,
  isRefreshingProvider: () -> Boolean,
  onPullOffsetChanged: (Float) -> Unit,
  onRefreshTriggered: () -> Unit,
  onRendererGone: (WebView) -> Unit,
  onRequestCamera: (PermissionRequest) -> Unit,
  onRequestLocation: (String, GeolocationPermissions.Callback) -> Unit,
  onShowFileChooser: (ValueCallback<Array<Uri>>) -> Unit,
): WebView {
  if (BuildConfig.DEBUG) {
    WebView.setWebContentsDebuggingEnabled(true)
  }

  return PullToRefreshWebView(
    context = context,
    touchSlopPx = touchSlopPx,
    topEdgeZonePx = topEdgeZonePx,
    triggerPullPx = triggerPullPx,
    maxPullPx = maxPullPx,
    isRefreshingProvider = isRefreshingProvider,
    onPullOffsetChanged = onPullOffsetChanged,
    onRefreshTriggered = onRefreshTriggered,
  ).apply {
    layoutParams =
      ViewGroup.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.MATCH_PARENT,
      )

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, true)
    }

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
          if (!url.isNullOrBlank() && url.startsWith("https://")) {
            onUrlVisited(url)
          }
          onCanGoBackChanged(view?.canGoBack() == true)
          val host = runCatching { Uri.parse(url).host }.getOrNull()
          onPageMeta(view?.title, host)
        }

        override fun onPageFinished(view: WebView?, url: String?) {
          super.onPageFinished(view, url)
          onPageFinished()
          (view as? PullToRefreshWebView)?.installScrollTracker()
          if (!url.isNullOrBlank() && url.startsWith("https://")) {
            onUrlVisited(url)
          }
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

        override fun onRenderProcessGone(
          view: WebView?,
          detail: RenderProcessGoneDetail?,
        ): Boolean {
          if (view != null) {
            onRendererGone(view)
          }
          return true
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

private tailrec fun Context.findActivity(): Activity? =
  when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
  }

private class PullToRefreshWebView(
  context: Context,
  private val touchSlopPx: Float,
  private val topEdgeZonePx: Float,
  private val triggerPullPx: Float,
  private val maxPullPx: Float,
  private val isRefreshingProvider: () -> Boolean,
  private val onPullOffsetChanged: (Float) -> Unit,
  private val onRefreshTriggered: () -> Unit,
) : WebView(context) {
  private var startX = 0f
  private var startY = 0f
  private var pullOriginY = 0f
  private var canStartPull = false
  private var isPulling = false
  private var currentPullPx = 0f
  private var touchToken = 0
  private var domCheckResolved = false
  private var domAtTop = false

  init {
    overScrollMode = OVER_SCROLL_NEVER
  }

  fun installScrollTracker() {
    evaluateJavascript(
      """
        (function() {
          if (window.__siPuprScrollInstalled) return;
          window.__siPuprScrollInstalled = true;
          window.__siPuprLastScrollTime = 0;
          window.addEventListener('scroll', function() {
            window.__siPuprLastScrollTime = Date.now();
          }, { capture: true, passive: true });
        })();
      """.trimIndent(),
      null,
    )
  }

  override fun onScrollChanged(l: Int, t: Int, oldl: Int, oldt: Int) {
    super.onScrollChanged(l, t, oldl, oldt)
    if (!isPulling && (t > 1 || t != oldt)) {
      canStartPull = false
      domAtTop = false
      domCheckResolved = true
    }
  }

  @SuppressLint("ClickableViewAccessibility")
  override fun onTouchEvent(event: MotionEvent): Boolean {
    if (event.pointerCount > 1 || event.actionMasked == MotionEvent.ACTION_POINTER_DOWN) {
      if (isPulling) {
        isPulling = false
        currentPullPx = 0f
        onPullOffsetChanged(0f)
      }
      touchToken += 1
      canStartPull = false
      domCheckResolved = false
      domAtTop = false
      return super.onTouchEvent(event)
    }

    when (event.actionMasked) {
      MotionEvent.ACTION_DOWN -> {
        startX = event.rawX
        startY = event.rawY
        pullOriginY = event.rawY
        isPulling = false
        currentPullPx = 0f
        touchToken += 1
        domCheckResolved = false
        domAtTop = false
        val startedInTopZone = event.y <= topEdgeZonePx
        canStartPull =
          startedInTopZone && scrollY <= 1 && !canScrollVertically(-1) && !isRefreshingProvider()
        if (canStartPull) {
          val myToken = touchToken
          val d = resources.displayMetrics.density.coerceAtLeast(1f)
          val cssX = (event.x / d).toInt()
          val cssY = (event.y / d).toInt()
          evaluateJavascript(buildIsAtTopScript(cssX, cssY)) { result ->
            if (myToken == touchToken) {
              domCheckResolved = true
              domAtTop = result == "true"
              if (!domAtTop) {
                canStartPull = false
              }
            }
          }
        }
      }
      MotionEvent.ACTION_MOVE -> {
        if (canStartPull) {
          val dx = event.rawX - startX
          val dy = event.rawY - startY
          if (!isPulling) {
            if (dy < -touchSlopPx || (abs(dx) > touchSlopPx && abs(dx) * 1.1f > abs(dy))) {
              canStartPull = false
            } else if (
              domCheckResolved &&
                domAtTop &&
                dy > touchSlopPx &&
                dy > abs(dx) * 1.6f &&
                scrollY <= 1 &&
                !canScrollVertically(-1)
            ) {
              isPulling = true
              pullOriginY = event.rawY
              val cancelEvent = MotionEvent.obtain(event).apply {
                action = MotionEvent.ACTION_CANCEL
              }
              super.onTouchEvent(cancelEvent)
              cancelEvent.recycle()
            }
          }
          if (isPulling) {
            currentPullPx = ((event.rawY - pullOriginY).coerceAtLeast(0f) * 0.5f).coerceAtMost(maxPullPx)
            onPullOffsetChanged(currentPullPx)
            return true
          }
        }
      }
      MotionEvent.ACTION_UP,
      MotionEvent.ACTION_CANCEL -> {
        touchToken += 1
        if (isPulling) {
          val shouldRefresh = event.actionMasked == MotionEvent.ACTION_UP && currentPullPx >= triggerPullPx
          val d = resources.displayMetrics.density.coerceAtLeast(1f)
          val cssX = (event.x / d).toInt()
          val cssY = (event.y / d).toInt()
          isPulling = false
          canStartPull = false
          domCheckResolved = false
          domAtTop = false
          currentPullPx = 0f
          onPullOffsetChanged(0f)
          if (shouldRefresh && scrollY <= 1 && !canScrollVertically(-1)) {
            evaluateJavascript(buildIsAtTopScript(cssX, cssY)) { result ->
              if (result == "true") {
                onRefreshTriggered()
              }
            }
          }
          return true
        }
        canStartPull = false
        domCheckResolved = false
        domAtTop = false
      }
    }

    return super.onTouchEvent(event)
  }

  private fun buildIsAtTopScript(cssX: Int, cssY: Int): String {
    return """
      (function() {
        try {
          if (Date.now() - (window.__siPuprLastScrollTime || 0) < 250) return false;
          if ((window.scrollY || window.pageYOffset || 0) > 1) return false;
          var se = document.scrollingElement;
          if (se && se.scrollTop > 1) return false;
          if (document.documentElement) {
            if (document.documentElement.scrollTop > 1) return false;
            if (document.documentElement.getBoundingClientRect().top < -1.5) return false;
          }
          if (document.body) {
            if (document.body.scrollTop > 1) return false;
            if (document.body.getBoundingClientRect().top < -1.5) return false;
          }
          var el = document.elementFromPoint($cssX, $cssY);
          if (el && el.closest && el.closest('.leaflet-container')) return false;
          while (el) {
            if (el.scrollTop > 1) return false;
            el = el.parentElement;
          }
          var all = document.getElementsByTagName('*');
          for (var i = 0; i < all.length; i++) {
            var node = all[i];
            if (node.scrollTop > 1 && node.scrollHeight > node.clientHeight + 2 && node.clientHeight > 60) {
              return false;
            }
          }
          var frames = document.getElementsByTagName('iframe');
          for (var j = 0; j < frames.length; j++) {
            try {
              var fw = frames[j].contentWindow;
              var fd = frames[j].contentDocument;
              if (fw && (fw.scrollY || fw.pageYOffset || 0) > 1) return false;
              if (fd && fd.scrollingElement && fd.scrollingElement.scrollTop > 1) return false;
            } catch (ignored) {}
          }
          return true;
        } catch (e) {
          return false;
        }
      })();
    """.trimIndent()
  }
}
