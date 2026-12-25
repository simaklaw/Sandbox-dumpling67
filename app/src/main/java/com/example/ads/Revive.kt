package com.example.ads

import android.content.Context

/** Продолжение после гибели для игр: что предложить и как выдать. Все решения принимает [AdManager]. */
object Revive {
    fun prepare(context: Context) {
        context.findActivity()?.let { AdServices.manager(it).preloadRewarded(it) }
    }

    fun offer(context: Context): ReviveOffer = AdServices.manager(context).reviveOffer()

    fun run(context: Context, onGranted: () -> Unit) {
        val activity = context.findActivity() ?: return
        val manager = AdServices.manager(activity)
        when (manager.reviveOffer()) {
            ReviveOffer.FREE -> onGranted()
            ReviveOffer.AD -> manager.showRewarded(activity, onGranted)
            ReviveOffer.NONE -> Unit
        }
    }
}
