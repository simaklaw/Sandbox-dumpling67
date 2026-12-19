package com.example.audio

import android.content.Context
import java.util.concurrent.ConcurrentHashMap

object SoundResourceResolver {
    private val resIdCache = ConcurrentHashMap<String, Int>()

    fun getRawResId(context: Context, fileName: String): Int {
        val cleanName = fileName.lowercase().trim()
        // Both the pond's direct tap and catalog animal variants use the paired call.
        when (cleanName) {
            "frog_ribbit", "animal_frog_1", "animal_frog_2", "animal_frog" -> return com.example.R.raw.toy_frog_pair
        }
        val cached = resIdCache[cleanName]
        if (cached != null) return cached

        try {
            val field = com.example.R.raw::class.java.getField(cleanName)
            val id = field.getInt(null)
            if (id != 0) {
                resIdCache[cleanName] = id
                return id
            }
        } catch (_: Throwable) {}

        val appContext = context.applicationContext
        var id = appContext.resources.getIdentifier(cleanName, "raw", "com.example")
        if (id == 0) {
            id = appContext.resources.getIdentifier(cleanName, "raw", appContext.packageName)
        }
        if (id != 0) resIdCache[cleanName] = id
        return id
    }
}
