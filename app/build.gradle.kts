import com.android.build.api.dsl.ApplicationExtension
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.kapt)
}

// Реквизиты релизной подписи читаются из keystore.properties в корне проекта
// (не в репозитории — секрет). Если файла нет (другой разработчик / CI без
// ключа), release собирается с debug-подписью, чтобы сборка не падала.
val keystorePropsFile = rootProject.file("keystore.properties")
val keystoreProps = Properties().apply {
    if (keystorePropsFile.exists()) keystorePropsFile.inputStream().use { load(it) }
}
val hasReleaseKeystore = keystorePropsFile.exists() &&
    rootProject.file(keystoreProps.getProperty("storeFile", "")).exists()

extensions.configure<ApplicationExtension> {
    namespace = "my.polik.musplay"
    compileSdk = 36

    defaultConfig {
        applicationId = "my.polik.musplay"
        minSdk = 30
        targetSdk = 35
        versionCode = 1
        versionName = "1.2"
    }

    signingConfigs {
        if (hasReleaseKeystore) {
            create("release") {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            // Свой релизный ключ, если есть keystore.properties; иначе — debug
            // (сборка не падает у тех, у кого ключа нет).
            signingConfig = if (hasReleaseKeystore) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }

    lint {
        // Room через kapt — осознанно: KSP релизится в связке с версией Kotlin
        // (последний — 2.3.x), под Kotlin 2.4.0 его ещё нет. Вернуться к KSP,
        // когда выйдет 2.4.x.
        disable += "KaptUsageInsteadOfKsp"
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.activity.compose)
    // Явная свежая версия fragment: транзитивно (tiles-renderer/watchface) объявлены
    // fragment 1.0–1.2.4, и lint-чек InvalidFragmentVersionForActivityResult из
    // androidx.activity валит `gradlew build` (он смотрит объявленные версии, а не резолв).
    implementation(libs.fragment.ktx)
    implementation(libs.core.ktx)
    implementation(libs.compose.foundation)
    implementation(libs.wear.compose.material3)
    implementation(libs.material3)
    implementation(libs.material.icons.core)
    implementation(libs.palette.ktx)
    implementation(libs.ui.tooling) // было libs.compose.ui.tooling
    implementation(libs.core.splashscreen)
    implementation(libs.guava)
    implementation(libs.play.services.wearable)
    implementation(libs.protolayout)
    implementation(libs.protolayout.material3)
    implementation(libs.tiles)
    implementation(libs.tiles.tooling.preview)
    implementation(libs.ui)
    implementation(libs.ui.graphics)
    implementation(libs.ui.tooling.preview)
    implementation(libs.watchface.complications.data.source.ktx)
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.session)
    implementation(libs.media3.common)
    implementation(libs.media3.ui)
    implementation(libs.documentfile)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    kapt(libs.room.compiler)
    kapt(libs.kotlin.metadata.jvm)
    implementation(libs.nanohttpd)
    implementation(libs.wear.input)
    implementation(libs.navigation.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.wear.tooling.preview)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)

    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.ui.test.junit4)

    debugImplementation(libs.tiles.renderer)
    debugImplementation(libs.tiles.tooling)
    debugImplementation(libs.ui.test.manifest)
    debugImplementation(libs.ui.tooling)
}