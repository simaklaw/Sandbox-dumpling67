package com.example.screens

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.example.shared.SoundManager
import java.io.ByteArrayInputStream
import java.util.concurrent.atomic.AtomicBoolean

private const val INTRO_HOST = "appassets.androidplatform.net"
private const val INTRO_URL = "https://$INTRO_HOST/intro/index.html"

/** Exact local asset allow-list; no network, file://, content://, or path traversal is exposed. */
private val INTRO_ASSETS = setOf(
    "intro/index.html",
    "intro/scene.js",
    "intro/GLTFLoader.js",
    "intro/BufferGeometryUtils.js",
    "intro/vfx/vfx-sheet.png",
    "intro/models/puzik.glb",
    "intro/models/teddy.glb",
    "intro/models/pelmen.glb",
    "intro/models/room.glb",
    "intro/models/logo.glb",
    "intro/models/backdrop.glb",
    "claw/three.module.min.js",
)

private fun introMime(path: String): Pair<String, String> = when {
    path.endsWith(".html") -> "text/html" to "utf-8"
    path.endsWith(".js") -> "text/javascript" to "utf-8"
    path.endsWith(".png") -> "image/png" to "utf-8"
    path.endsWith(".glb") -> "model/gltf-binary" to "utf-8"
    else -> "application/octet-stream" to "utf-8"
}

/** JS may request only named one-shot events; all calls are marshalled to Android's main thread. */
private class IntroBridge(private val dispatch: (String) -> Unit) {
    private val main = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun onIntroEvent(name: String) {
        if (name in INTRO_EVENTS) main.post { dispatch(name) }
    }
}

private val INTRO_EVENTS = setOf(
    "sleep_note", "wake_note", "magic", "burst", "reveal", "complete", "skip", "failed"
)

/** Six-second, fully offline 3D opener. A tap skips; Android pauses the WebView with the app. */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun IntroScreen(soundManager: SoundManager, onFinished: () -> Unit) {
    val context = LocalContext.current
    val latestOnFinished = rememberUpdatedState(onFinished)
    val completed = remember { AtomicBoolean(false) }

    val webView = remember(context, soundManager) {
        WebView(context).apply {
            setBackgroundColor(AndroidColor.rgb(7, 19, 45))
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = false
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.javaScriptCanOpenWindowsAutomatically = false
            settings.setSupportMultipleWindows(false)
            settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
            settings.mediaPlaybackRequiresUserGesture = true
            overScrollMode = android.view.View.OVER_SCROLL_NEVER
            isVerticalScrollBarEnabled = false
            isHorizontalScrollBarEnabled = false
            addJavascriptInterface(
                IntroBridge { event ->
                    when (event) {
                        "sleep_note" -> soundManager.play("rb_blue", 0.45f)
                        "wake_note" -> soundManager.play("rb_yellow", 0.5f)
                        "magic" -> soundManager.play("whoosh_soft", 0.55f)
                        "burst" -> soundManager.play("confetti_rain", 0.55f)
                        "reveal" -> soundManager.play("fanfare_short", 0.6f)
                        "complete", "skip", "failed" -> {
                            if (completed.compareAndSet(false, true)) latestOnFinished.value.invoke()
                        }
                    }
                },
                "Intro"
            )
            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(
                    view: WebView,
                    request: WebResourceRequest
                ): WebResourceResponse {
                    val uri = request.url
                    val path = uri.path?.removePrefix("/") ?: return notFound()
                    if (request.method != "GET" || uri.host != INTRO_HOST || path !in INTRO_ASSETS) {
                        return notFound()
                    }
                    return try {
                        val (mime, encoding) = introMime(path)
                        WebResourceResponse(mime, encoding, context.assets.open(path))
                    } catch (_: Exception) {
                        notFound()
                    }
                }

                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean = true
            }
            loadUrl(INTRO_URL)
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { webView.onPause() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { webView.onResume() }

    DisposableEffect(webView) {
        onDispose {
            webView.stopLoading()
            webView.removeJavascriptInterface("Intro")
            webView.destroy()
        }
    }

    Box(Modifier.fillMaxSize()) {
        AndroidView(modifier = Modifier.fillMaxSize(), factory = { webView })
    }
}

private fun notFound() = WebResourceResponse(
    "text/plain",
    "utf-8",
    404,
    "Not Found",
    emptyMap(),
    ByteArrayInputStream(ByteArray(0))
)

internal const val INTRO_SWIRL_START = 2.0f
internal const val INTRO_BURST = 2.8f
internal const val INTRO_ASSEMBLY = 3.2f
internal const val INTRO_FINAL = 4.5f
internal const val INTRO_TOTAL = 6.0f
