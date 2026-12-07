import java.time.LocalDate
import java.time.ZoneOffset
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

// Version name/code can be overridden from CI: -PversionCode=12 -PversionName=1.0.12
val vCode = (project.findProperty("versionCode") as String?)?.toIntOrNull() ?: 1
val vName = (project.findProperty("versionName") as String?) ?: "1.0.0"

android {
    namespace = "app.dotwave.music"
    compileSdk = 35

    defaultConfig {
        applicationId = "app.dotwave.music"
        minSdk = 26
        targetSdk = 35
        versionCode = vCode
        versionName = vName
        // Build info shown in Settings → About.
        val sha = (System.getenv("GITHUB_SHA") ?: "local").take(7)
        val date = LocalDate.now(ZoneOffset.UTC).toString()
        buildConfigField("String", "GIT_SHA", "\"$sha\"")
        buildConfigField("String", "BUILD_DATE", "\"$date\"")
        buildConfigField("String", "DEVELOPER", "\"mofjabed\"")
        buildConfigField("String", "REPO_URL", "\"https://github.com/mofjabed/Dotwave-music-for-Nothing-Phone\"")
    }

    // Release signing key comes from the environment (GitHub Actions secrets) and is
    // never stored in the repository. Without it, release builds use the debug key.
    val releaseKeystore = System.getenv("DOTWAVE_KEYSTORE")?.takeIf { it.isNotBlank() && file(it).exists() }
    signingConfigs {
        if (releaseKeystore != null) create("release") {
            storeFile = file(releaseKeystore)
            storePassword = System.getenv("DOTWAVE_KEYSTORE_PASSWORD")
            keyAlias = System.getenv("DOTWAVE_KEY_ALIAS")
            keyPassword = System.getenv("DOTWAVE_KEY_PASSWORD")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
        debug {
            applicationIdSuffix = ".debug"
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    testOptions {
        unitTests.isIncludeAndroidResources = true
        // Optional mirror for Robolectric's Android jars (set ROBOLECTRIC_REPO when Maven Central rate-limits).
        unitTests.all { t -> System.getenv("ROBOLECTRIC_REPO")?.let { t.systemProperty("robolectric.dependency.repo.url", it) } }
    }
    packaging { resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" } }
}

ksp { arg("room.schemaLocation", "$projectDir/schemas") }

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.service)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.session)
    implementation(libs.media3.datasource.okhttp)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.datastore.preferences)
    implementation(libs.okhttp)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.guava)
    implementation(libs.coil.compose)
    debugImplementation(libs.androidx.compose.ui.tooling)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.navigation.testing)
    testImplementation(libs.androidx.test.core)
}
