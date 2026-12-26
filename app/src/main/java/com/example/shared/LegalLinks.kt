package com.example.shared

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log

/** Юридические документы на сайте разработчика. Ссылки показываются только в настройках родителей. */
object LegalLinks {
    const val PRIVACY = "https://simaklaw.github.io/privacy/detskaya-ploshchadka/"
    const val TERMS = "https://simaklaw.github.io/terms/detskaya-ploshchadka/"
    const val PRIVACY_EN = "https://simaklaw.github.io/privacy/detskaya-ploshchadka/en/"
    const val TERMS_EN = "https://simaklaw.github.io/terms/detskaya-ploshchadka/en/"

    fun open(context: Context, url: String) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            Log.w("LegalLinks", "Нечем открыть $url", e)
        }
    }
}
