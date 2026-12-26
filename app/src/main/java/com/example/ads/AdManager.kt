package com.example.ads

import com.example.shared.ReviveOffer

enum class SkipReason { ADS_REMOVED, NO_PROVIDER, OFFLINE, TOO_EARLY, COOLDOWN, DAILY_LIMIT, HOME_DAILY_LIMIT, NOT_YET }

/** NONE — продолжения нет (нет сети или ролик не загружен), AD — за просмотр рекламы, FREE — реклама отключена. */

sealed interface AdDecision {
    data class Show(val format: AdFormat) : AdDecision
    data class Skip(val reason: SkipReason) : AdDecision
}

/** Хранилище счётчиков рекламы (SharedPreferences в приложении, память в тестах). */
interface AdStateStore {
    var launchCount: Int
    var lastShownMs: Long
    var dailyDate: String
    var dailyCount: Int
    var homeShownDate: String
    /** Сколько раз вышли из игр с последнего показа рекламы. */
    var exitsSinceAd: Int
}

/**
 * Единая точка решений о показе рекламы. Не показывает: при купленном `remove_ads`, без провайдера, офлайн,
 * в первые запуски, чаще кулдауна, сверх дневного лимита, на главном чаще раза в сутки, при выходе из игры —
 * только на каждый [AdConfig.EXITS_PER_AD]-й выход. Показ в игровой комнате и «при успехе» не предусмотрен вообще:
 * есть только два триггера, оба вне игрового процесса. Отдельно — ролик за продолжение после гибели
 * (только по нажатию кнопки, см. [reviveOffer]).
 */
class AdManager(
    private val store: AdStateStore,
    private val provider: AdProvider,
    private val adsRemoved: () -> Boolean,
    private val online: () -> Boolean,
    private val now: () -> Long = System::currentTimeMillis,
    private val today: () -> String,
    /** Debug-сборка: реклама (демо-блоки) с первого запуска, без пауз и суточных лимитов (счётчик выходов действует), чтобы её можно было проверить. */
    private val testMode: Boolean = false
) {
    /** Вызывать один раз за запуск процесса (из `onCreate`): считает запуски. */
    fun onAppLaunch() {
        store.launchCount = store.launchCount + 1
    }

    /**
     * Что предложить после гибели. Это добровольный показ по кнопке, поэтому суточный лимит и пауза между показами
     * на него не действуют. Купившим `remove_ads` продолжение достаётся без рекламы.
     */
    fun reviveOffer(): ReviveOffer = when {
        adsRemoved() -> ReviveOffer.FREE
        !online() -> ReviveOffer.NONE
        provider.isAvailable(AdFormat.REWARDED) -> ReviveOffer.AD
        provider.supportsRewarded -> ReviveOffer.LOADING
        else -> ReviveOffer.NONE
    }

    /** Подгрузка ролика заранее. Ролик только по кнопке, поэтому доступен и в первые запуски. */
    fun preloadRewarded(activity: android.app.Activity) {
        if (adsRemoved() || !online()) return
        provider.preloadRewarded(activity)
    }

    /** [onGranted] вызывается только после засчитанного просмотра. Сразу после ролика реклама при выходе не показывается. */
    fun showRewarded(activity: android.app.Activity, onGranted: () -> Unit) {
        if (reviveOffer() != ReviveOffer.AD) return
        provider.showRewarded(activity, onShown = { store.lastShownMs = now(); store.exitsSinceAd = 0 }, onFinished = { rewarded ->
            if (rewarded) onGranted()
            preloadRewarded(activity)
        })
    }

    val lastError: String? get() = provider.lastError

    fun decide(trigger: AdTrigger): AdDecision {
        if (adsRemoved()) return skip(SkipReason.ADS_REMOVED)
        val format = if (trigger == AdTrigger.LAUNCH) AdFormat.APP_OPEN else AdFormat.INTERSTITIAL
        if (!provider.isAvailable(format)) return skip(SkipReason.NO_PROVIDER)
        if (!online()) return skip(SkipReason.OFFLINE)
        if (trigger == AdTrigger.EXIT && store.exitsSinceAd < AdConfig.EXITS_PER_AD) return skip(SkipReason.NOT_YET)
        if (testMode) return AdDecision.Show(format)
        if (store.launchCount <= AdConfig.MIN_LAUNCH_BEFORE_FIRST_AD) return skip(SkipReason.TOO_EARLY)
        val t = now()
        if (store.lastShownMs != 0L && t - store.lastShownMs < AdConfig.GLOBAL_COOLDOWN_MS) return skip(SkipReason.COOLDOWN)
        val day = today()
        val dailyCount = if (store.dailyDate == day) store.dailyCount else 0
        if (dailyCount >= AdConfig.DAILY_LIMIT) return skip(SkipReason.DAILY_LIMIT)
        if (trigger == AdTrigger.LAUNCH && store.homeShownDate == day) return skip(SkipReason.HOME_DAILY_LIMIT)
        return AdDecision.Show(format)
    }

    /**
     * Подгрузка рекламы заранее. Не раньше, чем будет разрешено показывать: не при `remove_ads`, не офлайн и не в первые
     * запуски (в эти запуски SDK вообще не создаётся). Вызывать после первого кадра, не из `onCreate`.
     */
    fun preload(activity: android.app.Activity) {
        if (adsRemoved() || !online() || (!testMode && store.launchCount <= AdConfig.MIN_LAUNCH_BEFORE_FIRST_AD)) return
        provider.preload(activity)
    }

    /** Единственный путь показа: решение [decide], показ через провайдер, учёт лимитов по факту показа. */
    fun tryShow(activity: android.app.Activity, trigger: AdTrigger): Boolean {
        if (trigger == AdTrigger.EXIT) onGameExit()
        val d = decide(trigger) as? AdDecision.Show ?: return false
        provider.show(activity, d.format, onShown = { markShown(trigger) }, onFinished = { preload(activity) })
        return true
    }

    /** Считает выходы из игр: реклама положена только на каждый [AdConfig.EXITS_PER_AD]-й. */
    fun onGameExit() {
        store.exitsSinceAd = store.exitsSinceAd + 1
    }

    /** Вызывать, когда реклама реально показана на экране. */
    fun markShown(trigger: AdTrigger) {
        val day = today()
        store.dailyCount = (if (store.dailyDate == day) store.dailyCount else 0) + 1
        store.dailyDate = day
        store.lastShownMs = now()
        if (trigger == AdTrigger.EXIT) store.exitsSinceAd = 0
        if (trigger == AdTrigger.LAUNCH) store.homeShownDate = day
    }

    private fun skip(r: SkipReason) = AdDecision.Skip(r)
}
