// Скрипт восстановлен по коду проекта: экспорт из AI Studio Gradle-файлов не содержит.
// AGP 9 имеет встроенную поддержку Kotlin, плагин kotlin-android не нужен.
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.google.devtools.ksp)
    alias(libs.plugins.roborazzi)
}

apply(from = "toy-audio.gradle.kts")
tasks.matching { it.name == "preBuild" }.configureEach { dependsOn("renderToyAudio") }

android {
    sourceSets.getByName("main").res.srcDir(layout.buildDirectory.dir("generated/toyAudio/res"))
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

    buildTypes {
        debug {
            // Только демо-блоки Яндекса: боевые ID в debug не используются, чтобы не накручивать показы и не ловить блокировку.
            buildConfigField("String", "AD_UNIT_APP_OPEN", "\"demo-appopenad-yandex\"")
            buildConfigField("String", "AD_UNIT_INTERSTITIAL", "\"demo-interstitial-yandex\"")
        }
        release {
            buildConfigField("String", "AD_UNIT_APP_OPEN", "\"R-M-20423624-1\"")
            buildConfigField("String", "AD_UNIT_INTERSTITIAL", "\"R-M-20423624-2\"")
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Подпись релиза: ключи хранить ВНЕ репозитория и подключать через переменные окружения/CI-секреты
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
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.compose.material.icons.extended)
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
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}

// Схема Room экспортируется в app/schemas (лежит в репозитории): это основа будущих миграций и их тестов.
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}
