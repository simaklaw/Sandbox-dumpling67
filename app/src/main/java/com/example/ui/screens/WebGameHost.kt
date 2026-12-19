package com.example.ui.screens

import android.webkit.WebView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.delay

/** Give Compose a frame before Chromium starts on the UI thread. */
@Composable
internal fun WebGameHost(title: String, accent: Color, create: (ready: () -> Unit) -> WebView) {
    var attempt by remember { mutableIntStateOf(0) }
    key(attempt) {
        var start by remember { mutableStateOf(false) }
        var visible by remember { mutableStateOf(false) }
        var timeout by remember { mutableStateOf(false) }
        LaunchedEffect(visible) {
            if (!visible) {
                withFrameNanos { }
                withFrameNanos { }
                start = true
                delay(15000)
                timeout = true
            }
        }
        Box(Modifier.fillMaxSize().background(Color(0xFF252451)).statusBarsPadding().navigationBarsPadding()) {
            if (start) {
                val web = remember { create { visible = true } }
                LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { web.onPause() }
                LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { web.onResume() }
                AndroidView(factory = { web }, modifier = Modifier.fillMaxSize(), onRelease = {
                    it.stopLoading()
                    it.destroy()
                })
            }
            if (!visible) {
                Column(
                    Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF252451), Color(0xFF405991)))),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(title, color = Color.White, fontSize = 26.sp)
                    Spacer(Modifier.height(20.dp))
                    if (timeout) Button(onClick = { attempt++ }) { Text("Попробовать снова") }
                    else CircularProgressIndicator(color = accent)
                }
            }
        }
    }
}
