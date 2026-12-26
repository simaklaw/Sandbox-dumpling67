package com.example

import com.example.ads.*
import com.example.shared.ReviveOffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AdManagerTest {
    private class Mem : AdStateStore {
        override var launchCount = 0
        override var lastShownMs = 0L
        override var dailyDate = ""
        override var dailyCount = 0
        override var homeShownDate = ""
        override var exitsSinceAd = 0
    }

    private class Ready : AdProvider {
        override fun isAvailable(format: AdFormat) = true
        override fun preload(activity: android.app.Activity) = Unit
        override fun show(activity: android.app.Activity, format: AdFormat, onShown: () -> Unit, onFinished: () -> Unit) = onFinished()
    }

    private class Env {
        val store = Mem()
        var now = 1_000_000_000L
        var day = "2026-11-15"
        var removed = false
        var online = true
        var provider: AdProvider = Ready()
        fun manager() = AdManager(store, provider, { removed }, { online }, { now }, { day })
        fun launches(n: Int) = repeat(n) { manager().onAppLaunch() }
        fun exits(n: Int = AdConfig.EXITS_PER_AD) = repeat(n) { manager().onGameExit() }
    }

    private fun skip(r: SkipReason) = AdDecision.Skip(r)

    @Test
    fun noProviderMeansNoAds() {
        val e = Env().apply { provider = NoopProvider; launches(10) }
        e.exits()
        assertEquals(skip(SkipReason.NO_PROVIDER), e.manager().decide(AdTrigger.EXIT))
        assertEquals(skip(SkipReason.NO_PROVIDER), e.manager().decide(AdTrigger.LAUNCH))
    }

    @Test
    fun firstLaunchesAreAdFree() {
        val e = Env()
        e.exits()
        for (i in 1..AdConfig.MIN_LAUNCH_BEFORE_FIRST_AD) {
            e.launches(1)
            assertEquals("запуск $i", skip(SkipReason.TOO_EARLY), e.manager().decide(AdTrigger.LAUNCH))
            assertEquals(skip(SkipReason.TOO_EARLY), e.manager().decide(AdTrigger.EXIT))
        }
        e.launches(1)
        assertEquals(AdDecision.Show(AdFormat.APP_OPEN), e.manager().decide(AdTrigger.LAUNCH))
    }

    @Test
    fun removeAdsBlocksEverything() {
        val e = Env().apply { launches(10); removed = true }
        assertEquals(skip(SkipReason.ADS_REMOVED), e.manager().decide(AdTrigger.EXIT))
        assertEquals(skip(SkipReason.ADS_REMOVED), e.manager().decide(AdTrigger.LAUNCH))
    }

    @Test
    fun offlineNeverShows() {
        val e = Env().apply { launches(10); online = false }
        e.exits()
        assertEquals(skip(SkipReason.OFFLINE), e.manager().decide(AdTrigger.EXIT))
    }

    @Test
    fun globalCooldownBlocksRepeatThenReleases() {
        val e = Env().apply { launches(10) }
        e.exits()
        val m = e.manager()
        assertEquals(AdDecision.Show(AdFormat.INTERSTITIAL), m.decide(AdTrigger.EXIT))
        m.markShown(AdTrigger.EXIT)
        e.exits()
        assertEquals(skip(SkipReason.COOLDOWN), m.decide(AdTrigger.EXIT))      // тут же
        e.now += AdConfig.GLOBAL_COOLDOWN_MS - 1
        assertEquals(skip(SkipReason.COOLDOWN), m.decide(AdTrigger.EXIT))      // чуть раньше
        e.now += 1
        assertEquals(AdDecision.Show(AdFormat.INTERSTITIAL), m.decide(AdTrigger.EXIT))
    }

    @Test
    fun dailyLimitAndNewDayReset() {
        val e = Env().apply { launches(10) }
        e.exits()
        val m = e.manager()
        repeat(AdConfig.DAILY_LIMIT) {
            assertTrue(m.decide(AdTrigger.EXIT) is AdDecision.Show)
            m.markShown(AdTrigger.EXIT)
            e.exits()
            e.now += AdConfig.GLOBAL_COOLDOWN_MS
        }
        assertEquals(skip(SkipReason.DAILY_LIMIT), m.decide(AdTrigger.EXIT))
        e.day = "2026-11-16"
        assertTrue(m.decide(AdTrigger.EXIT) is AdDecision.Show)
    }

    @Test
    fun homeCardOncePerDay() {
        val e = Env().apply { launches(10) }
        e.exits()
        val m = e.manager()
        assertTrue(m.decide(AdTrigger.LAUNCH) is AdDecision.Show)
        m.markShown(AdTrigger.LAUNCH)
        e.now += AdConfig.GLOBAL_COOLDOWN_MS * 2
        assertEquals(skip(SkipReason.HOME_DAILY_LIMIT), m.decide(AdTrigger.LAUNCH))
        assertTrue(m.decide(AdTrigger.EXIT) is AdDecision.Show) // выход из игры от этого не зависит
        e.day = "2026-11-16"
        assertTrue(m.decide(AdTrigger.LAUNCH) is AdDecision.Show)
    }

    @Test
    fun exitShowsOnlyEveryFourthTime() {
        val e = Env().apply { launches(10) }
        val m = e.manager()
        repeat(2) {
            repeat(AdConfig.EXITS_PER_AD - 1) {
                m.onGameExit()
                assertEquals(skip(SkipReason.NOT_YET), m.decide(AdTrigger.EXIT))
            }
            m.onGameExit()
            assertTrue(m.decide(AdTrigger.EXIT) is AdDecision.Show)
            m.markShown(AdTrigger.EXIT)
            e.now += AdConfig.GLOBAL_COOLDOWN_MS
        }
    }

    @Test
    fun decideDoesNotConsumeLimits_onlyMarkShownDoes() {
        val e = Env().apply { launches(10) }
        e.exits()
        val m = e.manager()
        repeat(20) { assertTrue(m.decide(AdTrigger.EXIT) is AdDecision.Show) }
        assertEquals(0, e.store.dailyCount)
    }

    @Test
    fun limitsAreSane() {
        assertTrue(AdConfig.GLOBAL_COOLDOWN_MS >= 5 * 60 * 1000L)
        assertTrue(AdConfig.DAILY_LIMIT in 1..4)
        assertTrue(AdConfig.CLICKABILITY_DELAY_MS >= 1500L)
        assertTrue(AdConfig.CLOSE_BUTTON_MIN_DP >= 48)
        assertTrue(AdConfig.MIN_LAUNCH_BEFORE_FIRST_AD >= 2)
        assertTrue(AdConfig.EXITS_PER_AD >= 4)
    }

    @Test
    fun reviveShowsLoadingUntilAdArrives() {
        val e = Env().apply {
            launches(1)
            provider = object : AdProvider by NoopProvider {
                override val supportsRewarded get() = true
            }
        }
        assertEquals(ReviveOffer.LOADING, e.manager().reviveOffer())
    }

    @Test
    fun testModeSkipsLimitsButNotRemoveAds() {
        val e = Env().apply { launches(1) }
        var removed = false
        val m = AdManager(e.store, Ready(), { removed }, { true }, { e.now }, { e.day }, testMode = true)
        assertEquals(AdDecision.Show(AdFormat.APP_OPEN), m.decide(AdTrigger.LAUNCH))
        m.markShown(AdTrigger.LAUNCH)
        assertEquals(skip(SkipReason.NOT_YET), m.decide(AdTrigger.EXIT))
        e.exits()
        assertEquals(AdDecision.Show(AdFormat.INTERSTITIAL), m.decide(AdTrigger.EXIT))
        removed = true
        assertEquals(skip(SkipReason.ADS_REMOVED), m.decide(AdTrigger.EXIT))
    }

    @Test
    fun reviveIsFreeWithoutAdsAndNeedsNetworkOtherwise() {
        val e = Env().apply { launches(10) }
        assertEquals(ReviveOffer.AD, e.manager().reviveOffer())
        e.online = false
        assertEquals(ReviveOffer.NONE, e.manager().reviveOffer())
        e.removed = true
        assertEquals(ReviveOffer.FREE, e.manager().reviveOffer())
        e.removed = false
        e.online = true
        e.provider = NoopProvider
        assertEquals(ReviveOffer.NONE, e.manager().reviveOffer())
    }
}
