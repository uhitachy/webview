package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.WebApkConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.webApkDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "webapk_preferences")

class WebApkPreferences(private val context: Context) {
  private object Keys {
    val TARGET_URL = stringPreferencesKey("target_url")
    val JS_ENABLED = booleanPreferencesKey("js_enabled")
    val DOM_STORAGE_ENABLED = booleanPreferencesKey("dom_storage_enabled")
    val CAMERA_ENABLED = booleanPreferencesKey("camera_enabled")
    val GPS_ENABLED = booleanPreferencesKey("gps_enabled")
    val DESKTOP_UA = booleanPreferencesKey("desktop_ua")
    val ZOOM_CONTROLS = booleanPreferencesKey("zoom_controls")
    val OPEN_DIRECTLY = booleanPreferencesKey("open_directly_webview")
    val COMPLETED_STEPS = stringSetPreferencesKey("completed_tutorial_steps")
  }

  val configFlow: Flow<WebApkConfig> =
    context.webApkDataStore.data
      .catch { exception ->
        if (exception is IOException) {
          emit(androidx.datastore.preferences.core.emptyPreferences())
        } else {
          throw exception
        }
      }
      .map { prefs ->
        WebApkConfig(
          targetUrl = prefs[Keys.TARGET_URL]?.ifBlank { com.example.model.UrlValidator.DEFAULT_SITE_URL }
            ?: com.example.model.UrlValidator.DEFAULT_SITE_URL,
          javaScriptEnabled = prefs[Keys.JS_ENABLED] ?: true,
          domStorageEnabled = prefs[Keys.DOM_STORAGE_ENABLED] ?: true,
          cameraEnabled = prefs[Keys.CAMERA_ENABLED] ?: true,
          gpsEnabled = prefs[Keys.GPS_ENABLED] ?: true,
          desktopUserAgent = prefs[Keys.DESKTOP_UA] ?: false,
          zoomControlsEnabled = prefs[Keys.ZOOM_CONTROLS] ?: false,
          openDirectlyInWebView = prefs[Keys.OPEN_DIRECTLY] ?: true,
          completedStepIds = prefs[Keys.COMPLETED_STEPS] ?: emptySet(),
        )
      }

  suspend fun saveTargetUrl(url: String) {
    context.webApkDataStore.edit { it[Keys.TARGET_URL] = url }
  }

  suspend fun setJavaScriptEnabled(enabled: Boolean) {
    context.webApkDataStore.edit { it[Keys.JS_ENABLED] = enabled }
  }

  suspend fun setDomStorageEnabled(enabled: Boolean) {
    context.webApkDataStore.edit { it[Keys.DOM_STORAGE_ENABLED] = enabled }
  }

  suspend fun setCameraEnabled(enabled: Boolean) {
    context.webApkDataStore.edit { it[Keys.CAMERA_ENABLED] = enabled }
  }

  suspend fun setGpsEnabled(enabled: Boolean) {
    context.webApkDataStore.edit { it[Keys.GPS_ENABLED] = enabled }
  }

  suspend fun setDesktopUserAgent(enabled: Boolean) {
    context.webApkDataStore.edit { it[Keys.DESKTOP_UA] = enabled }
  }

  suspend fun setZoomControlsEnabled(enabled: Boolean) {
    context.webApkDataStore.edit { it[Keys.ZOOM_CONTROLS] = enabled }
  }

  suspend fun setOpenDirectlyInWebView(enabled: Boolean) {
    context.webApkDataStore.edit { it[Keys.OPEN_DIRECTLY] = enabled }
  }

  suspend fun toggleStepCompleted(stepId: String) {
    context.webApkDataStore.edit { prefs ->
      val current = prefs[Keys.COMPLETED_STEPS]?.toMutableSet() ?: mutableSetOf()
      if (!current.add(stepId)) {
        current.remove(stepId)
      }
      prefs[Keys.COMPLETED_STEPS] = current
    }
  }
}
