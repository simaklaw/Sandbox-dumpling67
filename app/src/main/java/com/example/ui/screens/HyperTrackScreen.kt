package com.example.ui.screens

import android.annotation.SuppressLint
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.example.shared.LocalReviveGate
import com.example.audio.SoundEffectPlayer
import com.example.data.GameRepository
import java.io.ByteArrayInputStream

private const val HT_HOST = "appassets.androidplatform.net"
private const val HT_URL = "https://$HT_HOST/hypertrack/index.html"

private fun htMime(path: String): String = when {
    path.endsWith(".html") -> "text/html"
    path.endsWith(".js") -> "text/javascript"
    path.endsWith(".css") -> "text/css"
    path.endsWith(".png") -> "image/png"
    path.endsWith(".json") -> "application/json"
    else -> "application/octet-stream"
}

/**
 * Комната «Гипертрасса»: космический 3D-забег (игра владельца проекта, three.js r128, MIT) в WebView.
 * Всё лежит в assets/hypertrack и работает офлайн: запросы не к нашему виртуальному хосту глушатся,
 * шрифты системные, звук игра синтезирует сама (WebAudio), рекорды и ангар живут в localStorage WebView.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun HyperTrackScreen(
    repository: GameRepository,
    soundPlayer: SoundEffectPlayer
) {
    val context = LocalContext.current
    val reviveGate = LocalReviveGate.current
    LaunchedEffect(Unit) { reviveGate.prepare() }

    WebGameHost("Гипертрасса", Color(0xFF72F5FF)) { ready ->
        WebView(context).apply {
            setBackgroundColor(android.graphics.Color.parseColor("#05020F"))
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.mediaPlaybackRequiresUserGesture = false
            overScrollMode = android.view.View.OVER_SCROLL_NEVER
            isVerticalScrollBarEnabled = false
            isHorizontalScrollBarEnabled = false
            // мост для продолжения после гибели: страница локальная, методы отдают только «что предложить»
            val web = this
            addJavascriptInterface(object {
                @JavascriptInterface
                fun offer(): String {
                    val offer = reviveGate.offer()
                    if (offer == com.example.shared.ReviveOffer.LOADING) web.post { reviveGate.prepare() } // повтор неудачной загрузки
                    return offer.name
                }

                @JavascriptInterface
                fun error(): String = if (com.example.BuildConfig.DEBUG) reviveGate.lastError().orEmpty() else ""

                @JavascriptInterface
                fun revive() {
                    web.post { reviveGate.run { web.post { web.evaluateJavascript("window.htRevive&&htRevive()", null) } } }
                }
            }, "AndroidRevive")
            webViewClient = object : WebViewClient() {
                override fun onPageCommitVisible(view: WebView, url: String) {
                    if (url == HT_URL) ready()
                }

                override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                    val uri = request.url
                    val path = uri.path?.removePrefix("/")
                    if (uri.host != HT_HOST || path == null || !path.startsWith("hypertrack/") || path.contains("..")) {
                        return WebResourceResponse("text/plain", "utf-8", 404, "Not Found", emptyMap(), ByteArrayInputStream(ByteArray(0)))
                    }
                    return try {
                        WebResourceResponse(htMime(path), "utf-8", context.assets.open(path))
                    } catch (e: Exception) {
                        WebResourceResponse("text/plain", "utf-8", 404, "Not Found", emptyMap(), ByteArrayInputStream(ByteArray(0)))
                    }
                }

                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean = true
            }
            loadUrl(HT_URL)
        }
    }
}
