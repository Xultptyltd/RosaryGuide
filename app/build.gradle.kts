import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.hilt)
    alias(libs.plugins.ksp)
    alias(libs.plugins.roborazzi)
    alias(libs.plugins.google.services)
}

android {
    namespace = "app.rosaryguide.android"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }
    defaultConfig {
        // Registered in Firebase (rosary-guide-f5c02, 1:365777448061:android:0c7baf321c53b419c5d514).
        // Permanent once the first build is uploaded to Play.
        applicationId = "app.rosaryguide.android"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        // Matches iOS MARKETING_VERSION. versionCode must rise with every Play upload.
        versionName = "1.592"
        testInstrumentationRunner = "app.rosaryguide.android.RosaryGuideTestRunner"
        vectorDrawables.useSupportLibrary = true
    }
    // Upload key, kept outside git. Play App Signing re-signs with Google's app signing key.
    // Path: -Prosaryguide.keystoreProperties=/abs/path, or RG_KEYSTORE_PROPERTIES, or ./keystore.properties.
    val keystorePropertiesFile = (
        providers.gradleProperty("rosaryguide.keystoreProperties").orNull
            ?: providers.environmentVariable("RG_KEYSTORE_PROPERTIES").orNull
        )?.let(::file) ?: rootProject.file("keystore.properties")
    val uploadSigning = if (keystorePropertiesFile.isFile) {
        val props = Properties().apply { keystorePropertiesFile.inputStream().use(::load) }
        signingConfigs.create("upload") {
            storeFile = file(props.getProperty("storeFile"))
            storePassword = props.getProperty("storePassword")
            keyAlias = props.getProperty("keyAlias")
            keyPassword = props.getProperty("keyPassword")
        }
    } else {
        null
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            // Unsigned when no keystore.properties is present (CI, other machines).
            signingConfig = uploadSigning
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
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
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    testOptions {
        animationsDisabled = true
        unitTests {
            isIncludeAndroidResources = true
            isReturnDefaultValues = true
        }
    }
}

roborazzi {
    outputDir.set(file("/workspace/android/shots/parity"))
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:data"))
    implementation(project(":core:designsystem"))
    implementation(project(":feature:onboarding"))
    implementation(project(":feature:today"))
    implementation(project(":feature:learn"))
    implementation(project(":feature:feasts"))
    implementation(project(":feature:profile"))
    implementation(project(":feature:pray"))
    implementation(project(":feature:settings"))
    implementation(project(":sync"))
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    // App Check, monitor only (enforcement is a console switch, left off): Play Integrity in
    // release, the debug provider in debug builds. See docs/play-release/app-check-plan.md.
    implementation(libs.firebase.appcheck)
    releaseImplementation(libs.firebase.appcheck.playintegrity)
    debugImplementation(libs.firebase.appcheck.debug)
    implementation(project(":notifications"))
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.play.review.ktx)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.lottie.compose)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.navigation.compose)

    testImplementation(libs.junit)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.junit)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.roborazzi.junit.rule)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.hilt.android.testing)
    kspAndroidTest(libs.hilt.compiler)
    androidTestImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.test.core)
}
