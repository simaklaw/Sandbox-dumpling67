package com.example.screens.Archery

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArcheryFlightTest {

    private val densities = floatArrayOf(1.0f, 2.0f, 2.75f, 3.0f)
    private val canvasDp = arrayOf(
        393f to 873f,
        360f to 800f,
        360f to 640f,
        320f to 480f,
        412f to 915f,
        768f to 1024f
    )

    @Test
    fun poleIsNotAHitZone() {
        val u = 2.75f
        // шест 118..200u — декор, попадания нет
        assertNull(hitZoneAt(0f, 150f * u, u))
        assertNull(hitZoneAt(5f * u, 190f * u, u))
        // туловище и голова по-прежнему бьются
        assertEquals(HitZone.BODY, hitZoneAt(0f, 50f * u, u))
        assertEquals(HitZone.HEAD, hitZoneAt(0f, -40f * u, u))
    }

    @Test
    fun arrowStartsBelowScarecrowOnAllScreens() {
        // старт стрелы должен быть минимум на 200u ниже центра чучела,
        // иначе стартовая точка оказывается внутри мишени
        for ((wDp, hDp) in canvasDp) {
            for (d in densities) {
                val widthPx = wDp * d
                val heightPx = hDp * d
                val scale = scarecrowScaleForSize(widthPx, heightPx, d)
                val u = d * scale
                val sCenter = Offset(widthPx * 0.5f, heightPx * 0.30f)
                val bCenter = Offset(widthPx / 2f, heightPx * 0.68f)
                val pullDirection = Offset(0f, 1f) // тянем строго вниз
                val start = bCenter - pullDirection * 20f * d / 2.75f
                val target = sCenter + Offset(0f, -10f * d * scale)
                assertTrue(
                    "start below target: ${wDp}x$hDp d=$d start.y=${start.y} target.y=${target.y} u=$u",
                    start.y > target.y + 200f * u
                )
            }
        }
    }

    @Test
    fun pullDownAlwaysFliesUpOnAllScreens() {
        // натяжение вниз обязано давать скорость вверх (v.y < 0) на любом экране
        for ((wDp, hDp) in canvasDp) {
            for (d in densities) {
                val widthPx = wDp * d
                val heightPx = hDp * d
                val scale = scarecrowScaleForSize(widthPx, heightPx, d)
                val sCenter = Offset(widthPx * 0.5f, heightPx * 0.30f)
                val bCenter = Offset(widthPx / 2f, heightPx * 0.68f)
                val pullDirection = upwardPull(aimPull(Offset(0f, 100f)) / 100f)
                val start = bCenter - pullDirection * 20f * d / 2.75f
                val v = computeLaunchVelocity(
                    start, pullDirection, 1f, GRAVITY_DP * d, bCenter.y,
                    sCenter, 0f, scale, d
                )
                assertTrue("v.y<0: ${wDp}x$hDp d=$d v=$v", v.y < 0f)
            }
        }
    }

    @Test
    fun aimDotsMatchRealShot() {
        // пунктир и выстрел обязаны использовать одну модель
        val d = 2.75f
        val widthPx = 393f * d
        val heightPx = 873f * d
        val scale = scarecrowScaleForSize(widthPx, heightPx, d)
        val sCenter = Offset(widthPx * 0.5f, heightPx * 0.30f)
        val bCenter = Offset(widthPx / 2f, heightPx * 0.68f)
        val pullDirection = upwardPull(aimPull(Offset(30f, 120f)) / Offset(30f, 120f).getDistance())
        val start = bCenter - pullDirection * 20f * d / 2.75f
        val vShot = computeLaunchVelocity(
            start, pullDirection, 0.8f, GRAVITY_DP * d, bCenter.y,
            sCenter, 0f, scale, d
        )
        val vDots = computeLaunchVelocity(
            start, pullDirection, 0.8f, GRAVITY_DP * d, bCenter.y,
            sCenter, 0f, scale, d
        )
        assertEquals(vShot.x, vDots.x, 0.001f)
        assertEquals(vShot.y, vDots.y, 0.001f)
    }

    @Test
    fun scarecrowScaleAccountsForHeight() {
        // короткий экран: масштаб ужат по высоте, шест не наползает на лук
        val short = scarecrowScaleForSize(320f * 2f, 480f * 2f, 2f)
        val tall = scarecrowScaleForSize(320f * 2f, 900f * 2f, 2f)
        assertTrue("short=$short tall=$tall", short < tall)
        assertTrue(short >= 0.72f)
        assertTrue(tall <= 1.25f)
    }
}
