plugins { alias(libs.plugins.android.application); alias(libs.plugins.kotlin.compose); alias(libs.plugins.kotlin.serialization) }
val key = providers.environmentVariable("SIGNING_FILE").orNull
val version = 1 to "1.0.0"
/** Only for the test of updating: where new versions are looked for. */ val updateFrom = providers.gradleProperty("updateFrom").orNull
android {
    namespace = "tenfold.app"
    compileSdk { version = release(37) { minorApiLevel = 1 } }
    defaultConfig {
        applicationId = "io.github.vikramma27.tenfold"; minSdk = 28; targetSdk = 36
        versionCode = providers.gradleProperty("code").orNull?.toInt() ?: version.first; versionName = providers.gradleProperty("name").orNull ?: version.second; testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "UPDATE_FROM", "\"${updateFrom ?: "https://github.com/vikramma27/tenfold/releases/"}\""); manifestPlaceholders["network"] = if (updateFrom != null) "@xml/network_test" else "@xml/network"
        ndk { abiFilters += (providers.gradleProperty("abis").orNull ?: "arm64-v8a").split(',') }
    }
    signingConfigs { if (key != null) create("release") { storeFile = file(key); storeType = "PKCS12"; storePassword = System.getenv("SIGNING_PASSWORD"); keyAlias = System.getenv("SIGNING_ALIAS") ?: "tenfold"; keyPassword = System.getenv("SIGNING_PASSWORD") } }
    buildTypes { /* Has another key, so no published version can go over it. */ debug { buildConfigField("String", "UPDATE_FROM", "\"https://127.0.0.1:1/\"") }; release { isMinifyEnabled = true; isShrinkResources = true; proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "keep.pro"); if (key != null) signingConfig = signingConfigs.getByName("release") } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    buildFeatures { compose = true; buildConfig = true }
    androidResources { noCompress += listOf("bin") }
    packaging { resources.excludes += setOf("META-INF/{AL2.0,LGPL2.1}", "META-INF/versions/**") }
    lint { checkReleaseBuilds = false }
}
dependencies {
    implementation(project(":core")); implementation(project(":voice")); implementation(libs.onnx.android)
    implementation(platform(libs.compose.bom)); implementation(libs.compose.ui); implementation(libs.compose.foundation); implementation(libs.activity.compose); implementation(libs.core.ktx); implementation(libs.lifecycle.compose); implementation(libs.lifecycle.process); implementation(libs.work); implementation(libs.serialization); implementation(libs.coroutines)
    androidTestImplementation(platform(libs.compose.bom)); androidTestImplementation(libs.compose.ui.test); androidTestImplementation(libs.test.runner); androidTestImplementation(libs.test.ext); androidTestImplementation(libs.test.core); androidTestImplementation(libs.uiautomator); debugImplementation(libs.compose.ui.test.manifest)
}
// The licence page in the app is the same text as NOTICES.md.
val notices = tasks.register<Copy>("notices") { into(layout.buildDirectory.dir("notices")); from(rootProject.file("NOTICES.md")) { into("papers"); rename { "licences.md" } }; from(rootProject.file("licences")) { into("papers") } }
android.sourceSets["main"].assets.srcDir(layout.buildDirectory.dir("notices").get().asFile)
tasks.configureEach { if (name.startsWith("merge") && name.endsWith("Assets") || name.startsWith("lint") || name.startsWith("generate") && name.contains("Lint")) dependsOn(notices) }
