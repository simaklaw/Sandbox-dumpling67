package com.example.ui.screens

import android.annotation.SuppressLint
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.foundation.border
import com.example.audio.SoundEffectPlayer
import com.example.data.GameRepository
import com.example.shared.SoundManager
import com.example.shared.rememberHaptics
import java.io.ByteArrayInputStream

/**
 * «Смешинки» (комната 21): пушистая смешинка Mochi-Puff из репозитория simaklaw/Smeschinki
 * (three.js, шерсть на шейдерах), запечённая в assets/smesh. Всё работает офлайн: запросы не к нашему
 * виртуальному хосту глушатся, камеры и сети нет. Тап по смешинке — «буп», поглаживание — тихое «мур»,
 * внизу четыре цвета шерсти. Звук делает Kotlin через мост AndroidSmesh (файлы sm3_*), вибрация — лёгкая.
 * Исходники страницы — tools/smeshinki_web (сборка esbuild → assets/smesh/smesh.js).
 */
private const val SM_HOST = "appassets.androidplatform.net"
private const val SM_URL = "https://$SM_HOST/smesh/index.html"

private fun smMime(path: String): String = when {
    path.endsWith(".html") -> "text/html"
    path.endsWith(".js") -> "text/javascript"
    else -> "application/octet-stream"
}

private val SM_SKINS = listOf(
    Color(0xFFFF9EC7) to Color(0xFF5E2BFF),
    Color(0xFFFDE68A) to Color(0xFF7C3F14),
    Color(0xFF67E8F9) to Color(0xFF131638),
    Color(0xFFBBF7D0) to Color(0xFF1E4631)
)

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun SmeshinkiScreen(
    repository: GameRepository,
    soundPlayer: SoundEffectPlayer
) {
    val context = LocalContext.current
    val soundManager = remember(soundPlayer) { SoundManager.getInstance(context, soundPlayer) }
    val haptics = rememberHaptics()
    var skin by remember { mutableIntStateOf(0) }
    val main = remember { Handler(Looper.getMainLooper()) }
    var lastPetMs = 0L
    var petIdx = 0

    val webView = remember {
        WebView(context).apply {
            setBackgroundColor(android.graphics.Color.parseColor("#FFD9C2"))
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = false
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            overScrollMode = android.view.View.OVER_SCROLL_NEVER
            isVerticalScrollBarEnabled = false
            isHorizontalScrollBarEnabled = false
            addJavascriptInterface(object {
                @JavascriptInterface fun boop() {
                    main.post { soundManager.playFxRaw("sm3_boop", 0.9f, 0.95f + (System.nanoTime() % 100) / 1000f); haptics.vibrateShort() }
                }
                @JavascriptInterface fun pet(strength: Float) {
                    main.post {
                        val now = System.currentTimeMillis()
                        if (now - lastPetMs < 220L) return@post
                        lastPetMs = now
                        petIdx = (petIdx + 1) % 3
                        soundManager.playFxRaw("sm3_pet${petIdx + 1}", 0.5f + 0.4f * strength.coerceIn(0f, 1f))
                    }
                }
                @JavascriptInterface fun ready() {}
            }, "AndroidSmesh")
            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                    val uri = request.url
                    val path = uri.path?.removePrefix("/")
                    if (uri.host != SM_HOST || path == null || !path.startsWith("smesh/") || path.contains("..")) {
                        return WebResourceResponse("text/plain", "utf-8", 404, "Not Found", emptyMap(), ByteArrayInputStream(ByteArray(0)))
                    }
                    return try {
                        WebResourceResponse(smMime(path), "utf-8", context.assets.open(path))
                    } catch (e: Exception) {
                        WebResourceResponse("text/plain", "utf-8", 404, "Not Found", emptyMap(), ByteArrayInputStream(ByteArray(0)))
                    }
                }

                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean = true
            }
            loadUrl(SM_URL)
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { webView.onPause() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { webView.onResume() }
    DisposableEffect(Unit) {
        onDispose {
            webView.removeJavascriptInterface("AndroidSmesh")
            webView.stopLoading()
            webView.destroy()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFFFFD9C2))) {
        AndroidView(factory = { webView }, modifier = Modifier.fillMaxSize())
        Row(
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 22.dp)
        ) {
            SM_SKINS.forEachIndexed { i, (tip, base) ->
                val picked = skin == i
                Box(
                    modifier = Modifier
                        .size(if (picked) 64.dp else 56.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(tip, base)))
                        .border(BorderStroke(if (picked) 4.dp else 2.dp, if (picked) Color.White else Color(0xB3FFFFFF)), CircleShape)
                        .clickable {
                            skin = i
                            webView.evaluateJavascript("setSkin($i)", null)
                            soundManager.playFxRaw("sm3_skin", 0.8f)
                            haptics.vibrateShort()
                        }
                )
            }
        }
    }
}
