package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.WebApkPreferences
import com.example.model.PermissionSnapshot
import com.example.model.UrlValidationResult
import com.example.model.UrlValidator
import com.example.model.WebApkConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PortalUiState(
  val activeUrl: String = UrlValidator.DEFAULT_SITE_URL,
  val isDiagnosticMode: Boolean = false,
  val pageTitle: String = "Soppeng Tengah",
  val currentHost: String = UrlValidator.DEFAULT_SITE_HOST,
  val reloadNonce: Int = 0,
  val clearCacheNonce: Int = 0,
  val permissionBannerDismissed: Boolean = false,
)

class WebApkViewModel(application: Application) : AndroidViewModel(application) {
  private val preferences = WebApkPreferences(application.applicationContext)

  val config: StateFlow<WebApkConfig> =
    preferences.configFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = WebApkConfig(),
    )

  private val _permissionSnapshot = MutableStateFlow(PermissionSnapshot())
  val permissionSnapshot: StateFlow<PermissionSnapshot> = _permissionSnapshot.asStateFlow()

  private val _portalState = MutableStateFlow(PortalUiState())
  val portalState: StateFlow<PortalUiState> = _portalState.asStateFlow()

  fun updatePermissionSnapshot(snapshot: PermissionSnapshot) {
    _permissionSnapshot.value = snapshot
  }

  fun updatePageMeta(title: String?, host: String?) {
    _portalState.update { state ->
      val cleanTitle =
        if (state.isDiagnosticMode) {
          "Uji Kamera & GPS"
        } else if (!title.isNullOrBlank() && !title.startsWith("http", ignoreCase = true)) {
          title.trim()
        } else {
          "Soppeng Tengah"
        }
      val cleanHost =
        if (state.isDiagnosticMode) {
          "Diagnostik Perangkat"
        } else if (!host.isNullOrBlank()) {
          host.removePrefix("www.")
        } else {
          UrlValidator.DEFAULT_SITE_HOST
        }
      state.copy(pageTitle = cleanTitle, currentHost = cleanHost)
    }
  }

  fun openHomeSite() {
    val homeUrl = config.value.targetUrl.ifBlank { UrlValidator.DEFAULT_SITE_URL }
    _portalState.update {
      it.copy(
        activeUrl = homeUrl,
        isDiagnosticMode = false,
        pageTitle = "Soppeng Tengah",
        currentHost = UrlValidator.DEFAULT_SITE_HOST,
        reloadNonce = it.reloadNonce + 1,
      )
    }
  }

  fun openDiagnosticPage() {
    _portalState.update {
      it.copy(
        activeUrl = UrlValidator.DIAGNOSTIC_URL,
        isDiagnosticMode = true,
        pageTitle = "Uji Kamera & GPS",
        currentHost = "Diagnostik Perangkat",
        reloadNonce = it.reloadNonce + 1,
      )
    }
  }

  fun triggerReload() {
    _portalState.update { it.copy(reloadNonce = it.reloadNonce + 1) }
  }

  fun clearCacheAndReload() {
    _portalState.update {
      it.copy(clearCacheNonce = it.clearCacheNonce + 1, reloadNonce = it.reloadNonce + 1)
    }
  }

  fun dismissPermissionBanner() {
    _portalState.update { it.copy(permissionBannerDismissed = true) }
  }

  fun setCameraEnabled(enabled: Boolean) {
    viewModelScope.launch { preferences.setCameraEnabled(enabled) }
  }

  fun setGpsEnabled(enabled: Boolean) {
    viewModelScope.launch { preferences.setGpsEnabled(enabled) }
  }

  fun setDesktopUserAgent(enabled: Boolean) {
    viewModelScope.launch { preferences.setDesktopUserAgent(enabled) }
  }

  fun setZoomControlsEnabled(enabled: Boolean) {
    viewModelScope.launch { preferences.setZoomControlsEnabled(enabled) }
  }

  fun saveDefaultUrl(rawUrl: String): UrlValidationResult {
    val result = UrlValidator.validate(rawUrl)
    if (result is UrlValidationResult.Valid) {
      viewModelScope.launch { preferences.saveTargetUrl(result.normalizedUrl) }
      _portalState.update {
        it.copy(
          activeUrl = result.normalizedUrl,
          isDiagnosticMode = false,
          reloadNonce = it.reloadNonce + 1,
        )
      }
    }
    return result
  }
}
