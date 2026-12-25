plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
}

// Тесты Gradle на Windows не находят классы, если в пути проекта есть кириллица.
// Тогда папку сборки можно вынести: ./gradlew testDebugUnitTest -PbuildDirOverride=C:/temp/trenapp-build
providers.gradleProperty("buildDirOverride").orNull?.let { layout.buildDirectory.set(file(it)) }

// Раздел «Достижения» выключен, пока его переделывают. true возвращает его целиком: строку на «Прогрессе», витрину
// и новые значки в итогах тренировки. Включая, решите, как показать полученное за это время: иначе всё новое
// поздравит разом после первой же тренировки (MotivationRepository.freshAchievements).
val achievements = false

android {
    namespace = "com.trenapp"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.trenapp.gym"
        minSdk = 26
        targetSdk = 36
        versionCode = 26
        versionName = "1.3.0"
        buildConfigField("boolean", "ACHIEVEMENTS", "$achievements")
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
        }
        release {
            // -Pfast: без сжатия, только чтобы быстро посмотреть экраны на эмуляторе. Выпускать так нельзя.
            val fast = providers.gradleProperty("fast").isPresent
            isMinifyEnabled = !fast
            isShrinkResources = !fast
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Пока нет своего ключа, релиз подписывается debug-ключом, чтобы APK можно было поставить.
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    androidResources {
        noCompress += listOf("webp")
        // Картинки значков весят 4 МБ: без раздела в APK им делать нечего.
        if (!achievements) ignoreAssetsPatterns += "!<dir>badges"
    }
}

kotlin {
    jvmToolchain(17)
}

room {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    testImplementation(libs.junit)
    testImplementation(libs.json)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.coroutines.android)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.icons.extended)
    debugImplementation(libs.compose.ui.tooling)

    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)

    implementation(libs.datastore.preferences)
    implementation(libs.coil.compose)
    implementation(libs.health.connect)
}
