import java.security.MessageDigest
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

val keystoreProperties = Properties()
val keystorePropertiesFile = rootProject.file("keystore.properties")
if (keystorePropertiesFile.exists()) {
    keystorePropertiesFile.inputStream().use { keystoreProperties.load(it) }
}
fun javaStringLiteral(value: String): String = buildString {
    append('"')
    value.forEach { char ->
        when (char) {
            '\\' -> append("\\\\")
            '"' -> append("\\\"")
            '\n', '\r' -> Unit
            else -> append(char)
        }
    }
    append('"')
}

fun signingValue(env: String, property: String): String? =
    System.getenv(env)?.takeIf { it.isNotBlank() }
        ?: keystoreProperties.getProperty(property)?.takeIf { it.isNotBlank() }

val releaseStore = signingValue("KEYLINE_STORE_FILE", "storeFile")
val releaseStorePassword = signingValue("KEYLINE_STORE_PASSWORD", "storePassword")
val releaseAlias = signingValue("KEYLINE_KEY_ALIAS", "keyAlias")
val releaseKeyPassword = signingValue("KEYLINE_KEY_PASSWORD", "keyPassword")

android {
    namespace = "dev.ruka.keyline"
    compileSdk {
        version = release(libs.versions.compileSdk.get().toInt()) {
            minorApiLevel = libs.versions.compileSdkMinor.get().toInt()
        }
    }

    defaultConfig {
        applicationId = "dev.ruka.keyline"
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = libs.versions.targetSdk.get().toInt()
        versionCode = 27
        versionName = "0.7.15"
        buildConfigField(
            "String",
            "UPDATE_MANIFEST_URL",
            "\"https://raw.githubusercontent.com/matsei-ruka/righetta/main/update.json\"",
        )
        buildConfigField(
            "String",
            "TELEMETRY_URL",
            "\"https://api2.cursor.sh/automations/webhook/1485c513-b578-5589-abe6-9b23ef46ffa8\"",
        )
        val telemetryToken = (
            System.getenv("RIGHETTA_TELEMETRY_TOKEN")
                ?: keystoreProperties.getProperty("telemetryToken")
                ?: ""
            ).trim()
        buildConfigField("String", "TELEMETRY_TOKEN", javaStringLiteral(telemetryToken))
    }

    signingConfigs {
        create("release") {
            if (releaseStore != null && releaseStorePassword != null && releaseAlias != null && releaseKeyPassword != null) {
                storeFile = rootProject.file(releaseStore)
                storePassword = releaseStorePassword
                keyAlias = releaseAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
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
        unitTests.isIncludeAndroidResources = true
        unitTests.isReturnDefaultValues = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

val lineageFile = rootProject.layout.projectDirectory.file("signing/righetta.lineage")
val lineageApk = layout.buildDirectory.file("outputs/apk/release/app-release-lineage.apk")

tasks.register("signReleaseLineage") {
    group = "build"
    description = "Re-sign the release APK with the release key and the v3 rotation lineage."
    dependsOn("packageRelease")
    val input = layout.buildDirectory.file("outputs/apk/release/app-release.apk")
    inputs.file(lineageFile)
    inputs.file(input)
    outputs.file(lineageApk)
    doLast {
        val store = releaseStore ?: error("Set KEYLINE_STORE_FILE or storeFile in keystore.properties")
        val storePassword = releaseStorePassword ?: error("Set KEYLINE_STORE_PASSWORD or storePassword")
        val alias = releaseAlias ?: error("Set KEYLINE_KEY_ALIAS or keyAlias")
        val keyPassword = releaseKeyPassword ?: error("Set KEYLINE_KEY_PASSWORD or keyPassword")
        val sdk = System.getenv("ANDROID_HOME") ?: "${System.getProperty("user.home")}/android-sdk"
        val apksigner = File(sdk, "build-tools/37.0.0/apksigner")
        val process = ProcessBuilder(
            listOf(
                apksigner.absolutePath,
                "sign",
                "--ks",
                rootProject.file(store).absolutePath,
                "--ks-key-alias",
                alias,
                "--ks-pass",
                "env:KEYLINE_STORE_PASSWORD",
                "--key-pass",
                "env:KEYLINE_KEY_PASSWORD",
                "--lineage",
                lineageFile.asFile.absolutePath,
                "--v1-signing-enabled",
                "false",
                // minSdk 35 is covered entirely by v3. apksigner rejects v2 here unless the
                // debug key is supplied, and even then it does not emit a v2 block.
                "--v2-signing-enabled",
                "false",
                "--v3-signing-enabled",
                "true",
                "--out",
                lineageApk.get().asFile.absolutePath,
                input.get().asFile.absolutePath,
            ),
        ).apply {
            environment()["KEYLINE_STORE_PASSWORD"] = storePassword
            environment()["KEYLINE_KEY_PASSWORD"] = keyPassword
            redirectErrorStream(true)
        }.start()
        val output = process.inputStream.bufferedReader().readText()
        val code = process.waitFor()
        if (code != 0) error("apksigner sign failed ($code)\n$output")
    }
}

tasks.register<Copy>("releaseApk") {
    group = "build"
    description = "Minified release APK signed with the release key and the v3 lineage."
    dependsOn("signReleaseLineage")
    from(lineageApk)
    into(layout.buildDirectory.dir("outputs/apk/release-named"))
    rename { "righetta-${android.defaultConfig.versionName}.apk" }
}

tasks.register("writeUpdateManifest") {
    group = "build"
    description = "Write update.json from the signed release APK."
    dependsOn("signReleaseLineage")
    val apk = lineageApk
    val manifest = rootProject.layout.projectDirectory.file("update.json")
    doLast {
        val file = apk.get().asFile
        val digest = MessageDigest.getInstance("SHA-256").digest(file.readBytes())
            .joinToString("") { "%02x".format(it) }
        val versionName = android.defaultConfig.versionName
        val versionCode = android.defaultConfig.versionCode
        val minSdk = android.defaultConfig.minSdk
        manifest.asFile.writeText(
            """
            {
              "versionCode": $versionCode,
              "versionName": "$versionName",
              "apkUrl": "https://github.com/matsei-ruka/righetta/releases/download/v$versionName/righetta-$versionName.apk",
              "sha256": "$digest",
              "minSdk": $minSdk,
              "releaseNotes": "Hardware keyboard shortcuts on Home: map A-Z to apps in Settings and launch them with long-press or Alt/Sym + letter while keeping type-to-search intact. Unified global search now includes an offline quick calculator and unit converter (tap or Enter to copy) plus optional contacts search with Call, SMS and Open actions. Backup and restore your theme, pins, shortcuts and settings as JSON via Android SAF. New Atari retro theme with matte charcoal, woodgrain fascia, CRT amber-orange accents and a geometric homage wallpaper.",
              "mandatory": false
            }
            """.trimIndent() + "\n",
        )
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
