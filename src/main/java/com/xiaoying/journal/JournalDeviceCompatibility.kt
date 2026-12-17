package com.xiaoying.journal

import android.content.Context
import android.os.Build
import android.os.PowerManager
import android.webkit.WebView
import org.json.JSONObject

internal object JournalDeviceCompatibility {
    const val RECOMMENDED_WEBVIEW_MAJOR = 111

    fun manufacturerKey(raw: String): String {
        val name = raw.trim().lowercase()
        return when {
            "xiaomi" in name || "redmi" in name || "poco" in name ->
                "xiaomi"
            "oppo" in name || "oneplus" in name || "realme" in name ->
                "oppo"
            "huawei" in name || "harmony" in name -> "huawei"
            "honor" in name -> "honor"
            "vivo" in name || "iqoo" in name -> "vivo"
            "samsung" in name -> "samsung"
            else -> "android"
        }
    }

    fun familyLabel(key: String): String = when (key) {
        "xiaomi" -> "Xiaomi HyperOS / MIUI"
        "oppo" -> "OPPO ColorOS / OnePlus / realme"
        "huawei" -> "Huawei HarmonyOS-compatible / EMUI"
        "honor" -> "Honor MagicOS"
        "vivo" -> "vivo OriginOS / Funtouch"
        "samsung" -> "Samsung One UI"
        else -> "Android"
    }

    fun webViewLabel(packageName: String): String {
        val name = packageName.trim().lowercase()
        return when {
            name.isBlank() -> "System WebView"
            "huawei" in name -> "Huawei WebView"
            "miui" in name && "webview" in name -> "Mi WebView"
            "google.android.webview" in name -> "Android System WebView"
            "heytap" in name || "coloros" in name || "oppo" in name ->
                "ColorOS WebView"
            "sec.android" in name -> "Samsung WebView"
            else -> packageName.trim()
        }
    }

    fun webViewMajor(versionName: String): Int? =
        Regex("^(\\d+)").find(versionName.trim())
            ?.groupValues
            ?.getOrNull(1)
            ?.toIntOrNull()

    fun describe(
        manufacturer: String,
        model: String,
        sdkInt: Int,
        androidRelease: String,
        webViewPackage: String,
        webViewVersion: String,
        backgroundUnrestricted: Boolean,
    ): JSONObject {
        val key = manufacturerKey(manufacturer)
        val major = webViewMajor(webViewVersion)
        return JSONObject()
            .put("manufacturerKey", key)
            .put("familyLabel", familyLabel(key))
            .put("model", model.trim())
            .put("sdkInt", sdkInt)
            .put("androidRelease", androidRelease.trim())
            .put("webViewPackage", webViewPackage.trim())
            .put("webViewLabel", webViewLabel(webViewPackage))
            .put("webViewVersion", webViewVersion.trim())
            .put("webViewMajor", major ?: JSONObject.NULL)
            .put(
                "webViewNeedsUpdate",
                major != null && major < RECOMMENDED_WEBVIEW_MAJOR,
            )
            .put("recommendedWebViewMajor", RECOMMENDED_WEBVIEW_MAJOR)
            .put("backgroundUnrestricted", backgroundUnrestricted)
    }

    fun collect(context: Context): JSONObject {
        val powerManager = context.getSystemService(
            Context.POWER_SERVICE,
        ) as? PowerManager
        val unrestricted = runCatching {
            powerManager?.isIgnoringBatteryOptimizations(
                context.packageName,
            ) == true
        }.getOrDefault(false)
        val provider = runCatching {
            WebView.getCurrentWebViewPackage()
        }.getOrNull()
        val version = runCatching {
            provider?.versionName.orEmpty()
        }.getOrDefault("")
        return describe(
            manufacturer = Build.MANUFACTURER.orEmpty(),
            model = Build.MODEL.orEmpty(),
            sdkInt = Build.VERSION.SDK_INT,
            androidRelease = Build.VERSION.RELEASE.orEmpty(),
            webViewPackage = provider?.packageName.orEmpty(),
            webViewVersion = version,
            backgroundUnrestricted = unrestricted,
        )
    }
}
