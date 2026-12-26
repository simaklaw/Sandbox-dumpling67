package com.example.ads

import android.content.Context
import com.example.shared.ReviveGate
import com.example.shared.ReviveOffer

/** Продолжение после гибели через рекламу: все решения принимает [AdManager]. */
class AdReviveGate(private val context: Context) : ReviveGate {
    override fun prepare() {
        context.findActivity()?.let { AdServices.manager(it).preloadRewarded(it) }
    }

    override fun offer(): ReviveOffer = AdServices.manager(context).reviveOffer()

    override fun lastError(): String? = AdServices.manager(context).lastError

    override fun run(onGranted: () -> Unit) {
        val activity = context.findActivity() ?: return
        val manager = AdServices.manager(activity)
        when (manager.reviveOffer()) {
            ReviveOffer.FREE -> onGranted()
            ReviveOffer.AD -> manager.showRewarded(activity, onGranted)
            ReviveOffer.NONE, ReviveOffer.LOADING -> Unit
        }
    }
}
