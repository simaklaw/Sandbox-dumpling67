package com.example.ads.yandex

import android.app.Activity
import android.content.Context
import com.example.ads.AdFormat
import com.example.ads.AdProvider
import com.my.target.common.MyTargetPrivacy
import com.yandex.mobile.ads.appopenad.AppOpenAd
import com.yandex.mobile.ads.appopenad.AppOpenAdEventListener
import com.yandex.mobile.ads.appopenad.AppOpenAdLoadListener
import com.yandex.mobile.ads.appopenad.AppOpenAdLoader
import com.yandex.mobile.ads.common.AdError
import com.yandex.mobile.ads.common.AdRequest
import com.yandex.mobile.ads.common.AdRequestError
import com.yandex.mobile.ads.common.ImpressionData
import com.yandex.mobile.ads.common.YandexAds
import com.yandex.mobile.ads.interstitial.InterstitialAd
import com.yandex.mobile.ads.interstitial.InterstitialAdEventListener
import com.yandex.mobile.ads.interstitial.InterstitialAdLoadListener
import com.yandex.mobile.ads.interstitial.InterstitialAdLoader
import com.yandex.mobile.ads.rewarded.Reward
import com.yandex.mobile.ads.rewarded.RewardedAd
import com.yandex.mobile.ads.rewarded.RewardedAdEventListener
import com.yandex.mobile.ads.rewarded.RewardedAdLoadListener
import com.yandex.mobile.ads.rewarded.RewardedAdLoader

/**
 * Яндекс Mobile Ads. SDK создаётся лениво: первый вызов [preload] (после того как [com.example.ads.AdManager] разрешил
 * рекламу). Детское приложение: перед инициализацией ставится `setAgeRestricted(true)`.
 * Вызывается только из главного потока. Любая ошибка загрузки/показа не мешает игре: реклама просто пропускается.
 */
class YandexAdProvider(
    private val appOpenUnitId: String,
    private val interstitialUnitId: String,
    private val rewardedUnitId: String
) : AdProvider {
    private var rewarded: RewardedAd? = null
    private var rewardedLoading = false
    private var rewardedWanted = false
    private var rewardedLoader: RewardedAdLoader? = null
    private var initStarted = false
    private var fullscreenWanted = false
    override var lastError: String? = null
        private set
    override val supportsRewarded get() = rewardedUnitId.isNotBlank()
    private var ready = false
    private var appOpen: AppOpenAd? = null
    private var interstitial: InterstitialAd? = null
    private var appOpenLoading = false
    private var interstitialLoading = false
    private var appOpenLoader: AppOpenAdLoader? = null
    private var interstitialLoader: InterstitialAdLoader? = null

    override fun isAvailable(format: AdFormat) = ready && when (format) {
        AdFormat.APP_OPEN -> appOpen != null
        AdFormat.INTERSTITIAL -> interstitial != null
        AdFormat.REWARDED -> rewarded != null
    }

    // Инициализация одна и асинхронная, поэтому «что грузить» запоминается флагами: иначе запрос,
    // пришедший во время инициализации, пропадал.
    override fun preload(activity: Activity) {
        fullscreenWanted = true
        loadWanted(activity.applicationContext)
    }

    override fun preloadRewarded(activity: Activity) {
        // без ID блока ролик не запрашивается
        if (rewardedUnitId.isBlank()) return
        rewardedWanted = true
        loadWanted(activity.applicationContext)
    }

    private fun loadWanted(app: Context) {
        if (!ready) {
            init(app)
            return
        }
        if (fullscreenWanted) {
            loadAppOpen(app)
            loadInterstitial(app)
        }
        if (rewardedWanted) loadRewarded(app)
    }

    private fun init(app: Context) {
        if (initStarted) return
        initStarted = true
        YandexAds.setAgeRestricted(true)
        // детское приложение: без персонализации и без местоположения
        YandexAds.setUserConsent(false)
        YandexAds.setLocationTracking(false)
        MyTargetPrivacy.setUserConsent(false)
        MyTargetPrivacy.setUserAgeRestricted(true) // VK Реклама в медиации: тоже детский режим
        YandexAds.initialize(app) {
            ready = true
            loadWanted(app)
        }
    }

    override fun showRewarded(activity: Activity, onShown: () -> Unit, onFinished: (rewarded: Boolean) -> Unit) {
        val ad = rewarded ?: return onFinished(false)
        rewarded = null
        var earned = false
        ad.setAdEventListener(object : RewardedAdEventListener {
            override fun onAdShown() = onShown()
            override fun onAdFailedToShow(adError: AdError) { ad.setAdEventListener(null); onFinished(false) }
            override fun onAdDismissed() { ad.setAdEventListener(null); onFinished(earned) }
            override fun onAdClicked() = Unit
            override fun onAdImpression(impressionData: ImpressionData?) = Unit
            override fun onRewarded(reward: Reward) { earned = true }
        })
        ad.show(activity)
    }

    private fun loadRewarded(app: Context) {
        if (rewarded != null || rewardedLoading) return
        rewardedLoading = true
        val loader = rewardedLoader ?: RewardedAdLoader(app).also { rewardedLoader = it }
        loader.loadAd(AdRequest.Builder(rewardedUnitId).build(), object : RewardedAdLoadListener {
            override fun onAdLoaded(rewardedAd: RewardedAd) { rewarded = rewardedAd; rewardedLoading = false; lastError = null }
            override fun onAdFailedToLoad(adRequestError: AdRequestError) { rewardedLoading = false; failed("с вознаграждением", adRequestError) }
        })
    }

    override fun show(activity: Activity, format: AdFormat, onShown: () -> Unit, onFinished: () -> Unit) {
        when (format) {
            AdFormat.APP_OPEN -> {
                val ad = appOpen ?: return onFinished()
                appOpen = null
                ad.setAdEventListener(object : AppOpenAdEventListener {
                    override fun onAdShown() = onShown()
                    override fun onAdFailedToShow(adError: AdError) { ad.setAdEventListener(null); onFinished() }
                    override fun onAdDismissed() { ad.setAdEventListener(null); onFinished() }
                    override fun onAdClicked() = Unit
                    override fun onAdImpression(impressionData: ImpressionData?) = Unit
                })
                ad.show(activity)
            }
            AdFormat.INTERSTITIAL -> {
                val ad = interstitial ?: return onFinished()
                interstitial = null
                ad.setAdEventListener(object : InterstitialAdEventListener {
                    override fun onAdShown() = onShown()
                    override fun onAdFailedToShow(adError: AdError) { ad.setAdEventListener(null); onFinished() }
                    override fun onAdDismissed() { ad.setAdEventListener(null); onFinished() }
                    override fun onAdClicked() = Unit
                    override fun onAdImpression(impressionData: ImpressionData?) = Unit
                })
                ad.show(activity)
            }
            AdFormat.REWARDED -> return onFinished() // только через showRewarded
        }
        // Следующую рекламу сразу не грузим: её подгрузит AdManager.preload после закрытия, если ещё разрешено.
    }

    private fun loadAppOpen(app: Context) {
        if (appOpen != null || appOpenLoading) return
        appOpenLoading = true
        val loader = appOpenLoader ?: AppOpenAdLoader(app).also { appOpenLoader = it }
        loader.loadAd(AdRequest.Builder(appOpenUnitId).build(), object : AppOpenAdLoadListener {
            override fun onAdLoaded(appOpenAd: AppOpenAd) { appOpen = appOpenAd; appOpenLoading = false }
            // Без повторных попыток: ошибка загрузки — просто нет рекламы до следующей подгрузки.
            override fun onAdFailedToLoad(adRequestError: AdRequestError) { appOpenLoading = false; failed("при открытии", adRequestError) }
        })
    }

    private fun failed(kind: String, error: AdRequestError) {
        lastError = "$kind: ${error.code} ${error.description}"
        android.util.Log.w("Ads", "Реклама не загрузилась, $lastError")
    }

    private fun loadInterstitial(app: Context) {
        if (interstitial != null || interstitialLoading) return
        interstitialLoading = true
        val loader = interstitialLoader ?: InterstitialAdLoader(app).also { interstitialLoader = it }
        loader.loadAd(AdRequest.Builder(interstitialUnitId).build(), object : InterstitialAdLoadListener {
            override fun onAdLoaded(interstitialAd: InterstitialAd) { interstitial = interstitialAd; interstitialLoading = false }
            override fun onAdFailedToLoad(adRequestError: AdRequestError) { interstitialLoading = false; failed("между играми", adRequestError) }
        })
    }
}
