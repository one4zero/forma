import java.util.Properties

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

// Свой ключ лежит в keystore/ и в репозиторий не попадает. Без него (например, у того, кто скачал исходники) релиз
// подписывается debug-ключом: собрать и посмотреть можно, но поверх настоящего приложения такой APK не встанет.
val signingKey = Properties().apply {
    rootProject.file("keystore/key.properties").takeIf { it.exists() }?.reader()?.use { load(it) }
}

// Сервер для входа и синхронизации: ключ, проект и номер для входа через Google. Репозиторий открытый, поэтому они
// лежат рядом с ключом подписи. Без файла приложение собирается и работает без аккаунта.
val cloud = Properties().apply {
    // -PnoAccount: собрать без аккаунта и синхронизации.
    if (!providers.gradleProperty("noAccount").isPresent) {
        rootProject.file("keystore/firebase.properties").takeIf { it.exists() }?.reader()?.use { load(it) }
    }
}

// Ключ загрузки: им подписан только пакет для Google Play, а сам магазин подписывает приложение своим ключом из keystore/.
val uploadKey = Properties().apply {
    rootProject.file("keystore/upload.properties").takeIf { it.exists() }?.reader()?.use { load(it) }
}

// Проба синхронизации на эмуляторе Firebase: -PcloudTest=10.0.2.2. Такую сборку никому не отдавать.
val cloudTest = providers.gradleProperty("cloudTest").orNull.orEmpty()

android {
    namespace = "com.trenapp"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.kuwatup.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 41
        versionName = "1.8.1"
        buildConfigField("boolean", "ACHIEVEMENTS", "$achievements")
        // Вкладка «Советы» в «Прогрессе» выключена, пока её не переделают. Код и тексты на месте. Прежде чем включать:
        // страницу о беременности человек должен открывать сам, а не получать из-за пола в анкете.
        buildConfigField("boolean", "ADVICE", "false")
        // Сборка для Google Play: без ссылки на APK, без Health Connect и без того, что магазин просит обосновать.
        buildConfigField("boolean", "STORE", "false")
        buildConfigField("String", "CLOUD_KEY", "\"${cloud.getProperty("apiKey", "")}\"")
        buildConfigField("String", "CLOUD_PROJECT", "\"${cloud.getProperty("project", "")}\"")
        buildConfigField("String", "CLOUD_CLIENT", "\"${cloud.getProperty("webClientId", "")}\"")
        buildConfigField("String", "CLOUD_TEST", "\"$cloudTest\"")
        manifestPlaceholders["cleartext"] = cloudTest.isNotEmpty()
    }

    signingConfigs {
        if (uploadKey.isNotEmpty()) create("upload") {
            storeFile = rootProject.file(uploadKey.getProperty("storeFile"))
            storePassword = uploadKey.getProperty("storePassword")
            keyAlias = uploadKey.getProperty("keyAlias")
            keyPassword = uploadKey.getProperty("keyPassword")
        }
        if (signingKey.isNotEmpty()) create("own") {
            storeFile = rootProject.file(signingKey.getProperty("storeFile"))
            storePassword = signingKey.getProperty("storePassword")
            keyAlias = signingKey.getProperty("keyAlias")
            keyPassword = signingKey.getProperty("keyPassword")
        }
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
            signingConfig = signingConfigs.findByName("own") ?: signingConfigs.getByName("debug")
        }
        // Пакет для Google Play: ./gradlew bundleStore. Отличия от release — в src/store и там, где BuildConfig.STORE.
        create("store") {
            initWith(getByName("release"))
            matchingFallbacks += "release"
            buildConfigField("boolean", "STORE", "true")
            // Без ключа загрузки пакет останется без подписи, и магазин его не примет: debug-ключ сюда не подставляем.
            signingConfig = signingConfigs.findByName("upload")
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
        // Подписи системы и календаря на языках приложения; остальные 70 языков библиотек не нужны.
        localeFilters += listOf("en", "ru", "tr")
        noCompress += listOf("webp")
        // Картинки значков весят 4 МБ: без раздела в APK им делать нечего.
        if (!achievements) ignoreAssetsPatterns += "!<dir>badges"
    }

    // Язык меняют и в самом приложении, поэтому из магазина нужны сразу все три.
    bundle { language { enableSplit = false } }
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
    // Настоящий SQLite для проверки триггеров и переноса базы; в приложение не попадает.
    testImplementation(libs.sqlite.jdbc)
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
    implementation(libs.credentials)
    implementation(libs.credentials.play)
    implementation(libs.googleid)
}
