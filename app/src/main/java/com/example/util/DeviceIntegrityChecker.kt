package com.example.util

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.core.content.ContextCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

enum class IntegrityCategory {
  DEVELOPER_OPTIONS,
  USB_DEBUGGING,
  MOCK_LOCATION,
  FAKE_GPS_APP,
}

data class SecurityViolation(
  val category: IntegrityCategory,
  val title: String,
  val detail: String,
)

object DeviceIntegrityChecker {
  private val KNOWN_FAKE_GPS_PACKAGES =
    listOf(
      "com.lexa.fakegps",
      "com.incorporateapps.fakegps.fre",
      "com.incorporateapps.fakegps",
      "com.blogspot.newapphorizons.fakegps",
      "com.rosteam.gpsemulator",
      "com.gsmartstudio.fakegps",
      "com.just4fun.fakegps",
      "ru.gavrikov.mocklocations",
      "com.fly.gps",
      "com.fakegps.mock",
      "com.lkr.fakelocation",
      "com.hopefactory2021.fakegpslocation",
      "org.hola.gpslocation",
      "com.pe.fakegps",
      "com.fakegps.location.joystick",
      "com.theappninjas.fakegpsjoystick",
    )

  fun check(
    context: Context,
    liveMockDetected: Boolean = false,
  ): List<SecurityViolation> {
    val violations = mutableListOf<SecurityViolation>()
    val cr = context.contentResolver

    // 1. Mode Pengembang (Developer Options)
    val devEnabled =
      runCatching {
        Settings.Global.getInt(cr, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) != 0
      }.getOrDefault(false) ||
        runCatching {
          Settings.Secure.getInt(cr, "development_settings_enabled", 0) != 0
        }.getOrDefault(false)
    if (devEnabled) {
      violations.add(
        SecurityViolation(
          category = IntegrityCategory.DEVELOPER_OPTIONS,
          title = "Mode Pengembang Aktif",
          detail = "Matikan Opsi Pengembang di Pengaturan perangkat untuk melanjutkan.",
        )
      )
    }

    // 2. USB Debugging (ADB)
    val adbEnabled =
      runCatching {
        Settings.Global.getInt(cr, Settings.Global.ADB_ENABLED, 0) != 0
      }.getOrDefault(false)
    if (adbEnabled) {
      violations.add(
        SecurityViolation(
          category = IntegrityCategory.USB_DEBUGGING,
          title = "USB Debugging Aktif",
          detail = "Nonaktifkan USB Debugging agar integritas perangkat tetap terjaga.",
        )
      )
    }

    // 3. Pengaturan Mock Location lama (Android < 6 atau skin OEM)
    @Suppress("DEPRECATION")
    val legacyMockSetting =
      runCatching {
        Settings.Secure.getString(cr, Settings.Secure.ALLOW_MOCK_LOCATION)
      }.getOrNull()
    val legacyMockEnabled =
      !legacyMockSetting.isNullOrBlank() && legacyMockSetting != "0"

    // 4. Deteksi Fake GPS / Mock GPS dari LocationManager (termasuk lokasi terakhir)
    val lastKnownMock = hasMockLastKnownLocation(context)
    if (legacyMockEnabled || lastKnownMock || liveMockDetected) {
      violations.add(
        SecurityViolation(
          category = IntegrityCategory.MOCK_LOCATION,
          title = "Fake GPS / Mock GPS Terdeteksi",
          detail = "Lokasi perangkat terdeteksi palsu atau menggunakan aplikasi lokasi tiruan.",
        )
      )
    }

    // 5. Deteksi aplikasi Fake GPS / Mock GPS yang terpasang (daftar package terarah tanpa QUERY_ALL_PACKAGES)
    val pm = context.packageManager
    val detectedApps = mutableListOf<String>()
    for (pkg in KNOWN_FAKE_GPS_PACKAGES) {
      runCatching {
        val appInfo =
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0))
          } else {
            @Suppress("DEPRECATION")
            pm.getApplicationInfo(pkg, 0)
          }
        val label = pm.getApplicationLabel(appInfo).toString().trim()
        detectedApps.add(label.ifEmpty { pkg })
      }
    }
    if (detectedApps.isNotEmpty()) {
      violations.add(
        SecurityViolation(
          category = IntegrityCategory.FAKE_GPS_APP,
          title = "Aplikasi Fake GPS Terpasang",
          detail = "Hapus aplikasi berikut: ${detectedApps.distinct().joinToString(", ")}.",
        )
      )
    }

    return violations
  }

  @SuppressLint("MissingPermission")
  private fun hasMockLastKnownLocation(context: Context): Boolean {
    if (!hasAnyLocationPermission(context)) return false
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return false
    val providers =
      buildList {
        add(LocationManager.GPS_PROVIDER)
        add(LocationManager.NETWORK_PROVIDER)
        add(LocationManager.PASSIVE_PROVIDER)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
          add(LocationManager.FUSED_PROVIDER)
        }
      }
    return providers.any { provider ->
      runCatching {
        lm.getLastKnownLocation(provider)?.let(::isMockLocation) == true
      }.getOrDefault(false)
    }
  }

  fun isMockLocation(location: Location): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      location.isMock
    } else {
      @Suppress("DEPRECATION")
      location.isFromMockProvider
    }
  }

  private fun hasAnyLocationPermission(context: Context): Boolean {
    val fine =
      ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED
    val coarse =
      ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED
    return fine || coarse
  }

  @SuppressLint("MissingPermission")
  fun observeViolations(
    context: Context,
    hasLocationPermission: Boolean,
  ): Flow<List<SecurityViolation>> =
    callbackFlow {
      val appContext = context.applicationContext
      val handler = Handler(Looper.getMainLooper())
      var liveMockDetected = false

      fun emitNow() {
        trySend(check(appContext, liveMockDetected = liveMockDetected))
      }

      emitNow()

      val observer =
        object : ContentObserver(handler) {
          override fun onChange(selfChange: Boolean, uri: Uri?) {
            emitNow()
          }
        }

      val cr = appContext.contentResolver
      val uris =
        listOf(
          Settings.Global.getUriFor(Settings.Global.DEVELOPMENT_SETTINGS_ENABLED),
          Settings.Global.getUriFor(Settings.Global.ADB_ENABLED),
          @Suppress("DEPRECATION")
          Settings.Secure.getUriFor(Settings.Secure.ALLOW_MOCK_LOCATION),
        )
      uris.forEach { uri ->
        if (uri != null) {
          runCatching { cr.registerContentObserver(uri, false, observer) }
        }
      }

      val lm = appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
      val locationListener =
        object : LocationListener {
          override fun onLocationChanged(location: Location) {
            if (isMockLocation(location) && !liveMockDetected) {
              liveMockDetected = true
              emitNow()
            }
          }

          @Deprecated("Deprecated in Java")
          override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit

          override fun onProviderEnabled(provider: String) = Unit

          override fun onProviderDisabled(provider: String) = Unit
        }

      if (hasLocationPermission && lm != null) {
        val providers =
          buildList {
            add(LocationManager.GPS_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
              add(LocationManager.FUSED_PROVIDER)
            }
          }
        providers.forEach { provider ->
          runCatching {
            if (lm.isProviderEnabled(provider)) {
              lm.requestLocationUpdates(provider, 3_000L, 0f, locationListener, Looper.getMainLooper())
            }
          }
        }
      }

      awaitClose {
        runCatching { cr.unregisterContentObserver(observer) }
        runCatching { lm?.removeUpdates(locationListener) }
      }
    }.distinctUntilChanged()
}
