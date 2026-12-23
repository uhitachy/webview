package com.example.model

import android.net.Uri

enum class AppTab(val label: String) {
  TUTORIAL("Tutorial"),
  WEBVIEW("WebView"),
  SETTINGS("Izin & Uji"),
}

enum class TutorialCategory(val label: String) {
  ALL("Semua"),
  MANIFEST("Manifest"),
  KOTLIN("Kotlin"),
  CAMERA("Kamera"),
  GPS("GPS"),
  BUILD("Build APK"),
}

data class TutorialStep(
  val id: String,
  val number: Int,
  val title: String,
  val summary: String,
  val category: TutorialCategory,
  val fileName: String,
  val details: List<String>,
  val tip: String? = null,
  val codeSnippet: String,
  val languageLabel: String = "Kotlin",
)

data class WebApkConfig(
  val targetUrl: String = UrlValidator.DEFAULT_SITE_URL,
  val javaScriptEnabled: Boolean = true,
  val domStorageEnabled: Boolean = true,
  val cameraEnabled: Boolean = true,
  val gpsEnabled: Boolean = true,
  val desktopUserAgent: Boolean = false,
  val zoomControlsEnabled: Boolean = false,
  val openDirectlyInWebView: Boolean = true,
  val completedStepIds: Set<String> = emptySet(),
)

data class PermissionSnapshot(
  val cameraGranted: Boolean = false,
  val fineLocationGranted: Boolean = false,
  val coarseLocationGranted: Boolean = false,
) {
  val anyLocationGranted: Boolean
    get() = fineLocationGranted || coarseLocationGranted

  val allReady: Boolean
    get() = cameraGranted && fineLocationGranted
}

sealed interface UrlValidationResult {
  data class Valid(val normalizedUrl: String) : UrlValidationResult

  data class Invalid(val message: String) : UrlValidationResult
}

object UrlValidator {
  const val DEFAULT_SITE_URL = "https://www.soppengtengah.puprsoppeng.web.id/"
  const val DEFAULT_SITE_HOST = "soppengtengah.puprsoppeng.web.id"
  const val DIAGNOSTIC_ORIGIN = "https://diagnostic.webapk.local"
  const val DIAGNOSTIC_URL = "$DIAGNOSTIC_ORIGIN/index.html"

  private val blockedSchemes = setOf("javascript", "file", "data", "content", "about", "blob")

  fun validate(raw: String): UrlValidationResult {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) {
      return UrlValidationResult.Invalid("Masukkan alamat URL website terlebih dahulu.")
    }
    if (trimmed.contains(' ') || trimmed.contains('\n') || trimmed.contains('\r')) {
      return UrlValidationResult.Invalid("URL tidak boleh mengandung spasi.")
    }

    val lower = trimmed.lowercase()
    val schemeSeparator = lower.indexOf(":")
    if (schemeSeparator > 0) {
      val scheme = lower.substring(0, schemeSeparator)
      if (scheme in blockedSchemes) {
        return UrlValidationResult.Invalid("Skema \"$scheme:\" tidak diizinkan demi keamanan.")
      }
      if (scheme == "http") {
        return UrlValidationResult.Invalid(
          "Gunakan HTTPS. Fitur kamera (getUserMedia) dan GPS di WebView mewajibkan koneksi HTTPS."
        )
      }
      if (scheme != "https") {
        return UrlValidationResult.Invalid("Hanya alamat HTTPS yang didukung oleh WebView ini.")
      }
    }

    val withScheme =
      if (lower.startsWith("https://")) trimmed else "https://$trimmed"

    val uri = runCatching { Uri.parse(withScheme) }.getOrNull()
      ?: return UrlValidationResult.Invalid("Format URL tidak valid.")

    val host = uri.host
    if (host.isNullOrBlank() || !host.contains('.')) {
      return UrlValidationResult.Invalid("Nama domain tidak valid. Contoh: websiteanda.com")
    }

    return UrlValidationResult.Valid(withScheme)
  }

  fun isSafeNavigationUri(uri: Uri?): Boolean {
    if (uri == null) return false
    return uri.scheme?.equals("https", ignoreCase = true) == true
  }

  fun isAllowedExternalScheme(uri: Uri?): Boolean {
    val scheme = uri?.scheme?.lowercase() ?: return false
    return scheme in setOf("tel", "mailto", "sms", "geo")
  }
}
