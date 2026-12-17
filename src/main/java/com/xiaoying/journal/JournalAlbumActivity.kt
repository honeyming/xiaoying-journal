package com.xiaoying.journal

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.webkit.WebSettings
import android.webkit.WebView
import java.io.File

class JournalAlbumActivity : Activity() {
    private lateinit var webView: WebView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val requestedPath = intent.getStringExtra(EXTRA_PATH).orEmpty()
        val albumRoot = File(filesDir, "journal-albums").canonicalFile
        val album = File(requestedPath).canonicalFile
        if (
            !album.isFile ||
            !album.canonicalPath.startsWith(
                albumRoot.canonicalPath + File.separator,
            )
        ) {
            finish()
            return
        }
        webView = WebView(this).apply {
            setBackgroundColor(Color.rgb(245, 239, 236))
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = true
            settings.allowContentAccess = true
            settings.cacheMode = WebSettings.LOAD_CACHE_ELSE_NETWORK
            loadUrl(album.toURI().toString())
        }
        setContentView(webView)
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (::webView.isInitialized && webView.canGoBack()) {
            webView.goBack()
        } else {
            super.onBackPressed()
        }
    }

    override fun onDestroy() {
        if (::webView.isInitialized) {
            webView.stopLoading()
            webView.removeAllViews()
            webView.destroy()
        }
        super.onDestroy()
    }

    companion object {
        const val EXTRA_PATH = "album_path"
    }
}
