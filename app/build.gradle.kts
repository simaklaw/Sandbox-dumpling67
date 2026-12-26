import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Random
import kotlin.math.*

// Скрипт восстановлен по коду проекта: экспорт из AI Studio Gradle-файлов не содержит.
// AGP 9 имеет встроенную поддержку Kotlin, плагин kotlin-android не нужен.
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.google.devtools.ksp)
    alias(libs.plugins.roborazzi)
}

// Игрушечный набор звуков генерируется в build-директорию при сборке.
// ВАЖНО: внутри doLast нельзя обращаться к переменным уровня скрипта — Kotlin DSL
// захватывает экземпляр скрипта, а configuration cache его не сериализует.
// Поэтому каталог вывода берётся локальным val внутри блока задачи.
val toyResDir = layout.buildDirectory.dir("generated/toyAudio/res").get().asFile

val renderToyAudio = tasks.register("renderToyAudio") {
    val outRoot = layout.buildDirectory.dir("generated/toyAudio/res")
    description = "Renders the original toy sound set into generated Android resources."
    outputs.dir(outRoot)
    // Страховка: даже если рендер не удастся сделать кешируемым, сборка не должна падать.
    notCompatibleWithConfigurationCache("WAV-рендер выполняется локальным кодом скрипта")
    doLast {
        val hz = 24000
        val raw = outRoot.get().dir("raw").asFile.apply { mkdirs() }

        fun pcm(name: String, n: Int, signal: (Int) -> Double) {
            val wav = ByteBuffer.allocate(44 + n * 2).order(ByteOrder.LITTLE_ENDIAN)
            wav.put("RIFF".toByteArray()).putInt(36 + n * 2).put("WAVEfmt ".toByteArray())
            wav.putInt(16).putShort(1).putShort(1).putInt(hz).putInt(hz * 2).putShort(2).putShort(16)
            wav.put("data".toByteArray()).putInt(n * 2)
            var peak = 0
            repeat(n) { i ->
                val sample = (signal(i) * 17400).roundToInt()
                require(sample in -19000..19000) { "$name: excessive peak at sample $i" }
                peak = max(peak, abs(sample))
                wav.putShort(sample.toShort())
            }
            check(peak > 0) { "$name: empty signal" }
            raw.resolve("toy_$name.wav").writeBytes(wav.array())
        }

        fun render(name: String, ms: Int, start: Double, end: Double, air: Double = 0.0) {
            val n = hz * ms / 1000
            val random = Random(67L)
            var wind = 0.0
            var phase = 0.0
            pcm(name, n) { i ->
                val x = i.toDouble() / (n - 1)
                phase += 2 * PI * (start + (end - start) * x) / hz
                val attack = sin(PI * 0.5 * min(1.0, i / 192.0))
                val envelope = attack * attack * (1 - x).pow(2) * exp(-1.8 * x)
                wind += 0.19 * (random.nextDouble() * 2 - 1 - wind)
                val note = 0.78 * sin(phase) + 0.16 * sin(phase * 2.01) * exp(-7 * x)
                (1 - air) * note * envelope + air * wind * sin(PI * x).pow(2)
            }
        }

        // toy_hop/puff/pad/wood/coin/prize — готовые OGG в res/raw (generate_runner_sounds.py); здесь их не рендерим.

        // Одно событие SoundPool: два горловых импульса с паузой-вдохом 95 мс.
        fun croak(ms: Int, pitch: Double, pulseHz: Double, seed: Long): DoubleArray {
            val n = hz * ms / 1000
            val rng = Random(seed)
            var phase = 0.0
            var breath = 0.0
            return DoubleArray(n) { i ->
                val t = i.toDouble() / hz
                val x = i.toDouble() / (n - 1)
                val open = 1 - exp(-t / 0.033)
                val pulse = sin(2 * PI * pulseHz * t)
                phase += 2 * PI * (pitch + 89 * open - 112 * x + 6 * pulse) / hz
                val throat = 0.26 * sin(phase) + 0.19 * sin(2 * phase) +
                    0.29 * open * sin(3 * phase) + 0.15 * open * sin(5 * phase)
                breath += 0.34 * (rng.nextDouble() * 2 - 1 - breath)
                val attack = sin(PI / 2 * min(1.0, t / 0.014)).pow(2)
                val release = sin(PI / 2 * min(1.0, (1 - x) / 0.52)).pow(2)
                attack * release * (throat * (0.78 + 0.22 * pulse) + 0.18 * breath * exp(-t / 0.021))
            }
        }

        val first = croak(195, 208.0, 32.0, 74L)
        val second = croak(230, 186.0, 28.0, 75L)
        val offset = first.size + hz * 95 / 1000
        pcm("frog_pair", offset + second.size) { i ->
            when {
                i < first.size -> first[i]
                i < offset -> 0.0
                else -> 0.92 * second[i - offset]
            }
        }
    }
}

// Ресурсы должны существовать до слияния ресурсов, генерации R и компиляции тестов.
tasks.matching {
    it.name == "preBuild" ||
        it.name.endsWith("Resources") ||
        it.name.endsWith("RFile")
}.configureEach { dependsOn(renderToyAudio) }

android {
    // File, а не Provider: AGP надёжно принимает каталог, которого ещё нет.
    sourceSets.getByName("main").res.srcDir(toyResDir)
    namespace = "com.example"
    compileSdk = 36

    defaultConfig {
        applicationId = "ru.simaklaw.playground" // для RuStore; namespace кода остаётся com.example. Менять после публикации нельзя
        minSdk = 24
        targetSdk = 36
        versionCode = 2
        versionName = "1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // Монетизация (лицензионные ключи через ЮKassa): выключена, пока backend не развёрнут.
        // Адрес backend без секретов; секреты ЮKassa живут только на сервере.
        buildConfigField("boolean", "MONETIZATION_ENABLED", "false")
        // Реклама Яндекса (Yandex Mobile Ads SDK): Ad Unit ID задаются по типам сборки ниже.
        buildConfigField("boolean", "ADS_ENABLED", "true")
        buildConfigField("String", "LICENSE_BACKEND_URL", "\"\"")
        // Публичный ключ Ed25519 (raw 32 байта в base64) для проверки лицензий; пусто, пока владелец не выдал пару ключей.
        buildConfigField("String", "LICENSE_PUBLIC_KEY", "\"\"")
    }

    // Подпись релиза: ключ хранится вне репозитория (секреты CI или переменные окружения).
    // Без них релиз собирается неподписанным — так CI проверяет, что он вообще собирается.
    val releaseStore = System.getenv("RELEASE_KEYSTORE_FILE")?.takeIf { it.isNotBlank() }
    signingConfigs {
        if (releaseStore != null) {
            create("release") {
                storeFile = file(releaseStore)
                storePassword = System.getenv("RELEASE_STORE_PASSWORD")
                keyAlias = System.getenv("RELEASE_KEY_ALIAS")
                keyPassword = System.getenv("RELEASE_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            // Только демо-блоки Яндекса: боевые ID в debug не используются, чтобы не накручивать показы и не ловить блокировку.
            buildConfigField("String", "AD_UNIT_APP_OPEN", "\"demo-appopenad-yandex\"")
            buildConfigField("String", "AD_UNIT_INTERSTITIAL", "\"demo-interstitial-yandex\"")
            buildConfigField("String", "AD_UNIT_REWARDED", "\"demo-rewarded-yandex\"")
        }
        release {
            buildConfigField("String", "AD_UNIT_APP_OPEN", "\"R-M-20738870-1\"")
            buildConfigField("String", "AD_UNIT_INTERSTITIAL", "\"R-M-20738870-2\"")
            // Rewarded ad unit: перед выпуском проверьте, что этот ID активен и привязан к нужному приложению в кабинете Яндекса.
            buildConfigField("String", "AD_UNIT_REWARDED", "\"R-M-20738870-3\"")
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (releaseStore != null) signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        buildConfig = true
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            isReturnDefaultValues = true
        }
    }
}

dependencies {
    // Базовое
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.core)
    // Сеть только для покупок в родительской зоне, пакет monetization/
    implementation(libs.okhttp)
    implementation(libs.kotlinx.serialization.json)
    // Ed25519 (проверка подписи лицензий на любом API, включая < 33)
    implementation(libs.tink.android)

    // Compose
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.lottie.compose)

    // База данных
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // Физика (раннер, пинбол)
    implementation(libs.jbox2d.library)

    // Тесты
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.androidx.core)
    testImplementation(libs.androidx.runner)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.roborazzi.junit.rule)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)

    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)

    implementation(libs.yandex.mobileads)
  implementation(libs.yandex.mediation.mytarget) // VK Реклама (myTarget) через медиацию Яндекса
  implementation(libs.mytarget.sdk) // нужен напрямую: детский режим MyTargetPrivacy
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}

// Схема Room экспортируется в app/schemas (лежит в репозитории): это основа будущих миграций и их тестов.
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}
