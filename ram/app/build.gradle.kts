import java.net.URI
import java.security.MessageDigest
import java.util.zip.ZipInputStream
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    kotlin("android")
    kotlin("plugin.compose")
}

android {
    namespace = "app.ram"
    compileSdk = 36
    defaultConfig {
        applicationId = "app.ram"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // -Pemulator builds for an Intel emulator instead of phones.
        ndk { abiFilters += if (providers.gradleProperty("emulator").isPresent) listOf("x86_64") else listOf("arm64-v8a", "armeabi-v7a") }
    }
    signingConfigs {
        // Updates only install over an app signed with the same key, so the key lives outside the repository.
        create("own") {
            storeFile = file(providers.gradleProperty("ram.keystore").getOrElse("none"))
            storePassword = providers.gradleProperty("ram.password").getOrElse("")
            keyAlias = "ram"
            keyPassword = storePassword
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName(if (providers.gradleProperty("ram.keystore").isPresent) "own" else "debug")
        }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    buildFeatures { compose = true }
    packaging {
        resources.excludes += "META-INF/{AL2.0,LGPL2.1}"
        jniLibs.useLegacyPackaging = true // compressed inside the APK: a third less to download
    }
    testOptions { unitTests.isIncludeAndroidResources = true }
}

kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }

/** Downloads the offline models and lays them out under assets/models. A zip is unpacked; anything else is copied as it is. */
abstract class FetchModels : DefaultTask() {
    @get:Input abstract val models: MapProperty<String, String>
    @get:OutputDirectory abstract val out: DirectoryProperty
    @get:Internal abstract val cache: DirectoryProperty

    @TaskAction fun run() {
        val root = out.get().asFile.apply { deleteRecursively() }.resolve("models").apply { mkdirs() }
        for ((url, spec) in models.get()) {
            val (name, sha) = spec.split(' ')
            val zip = cache.get().asFile.apply { mkdirs() }.resolve(url.substringAfterLast('/'))
            fun sum() = MessageDigest.getInstance("SHA-256").digest(zip.readBytes()).joinToString("") { "%02x".format(it) }
            if (!zip.exists() || sum() != sha) URI(url).toURL().openStream().use { i -> zip.outputStream().use { i.copyTo(it) } }
            check(sum() == sha) { "$url changed: expected $sha, got ${sum()}" }
            if (zip.extension != "zip") { zip.copyTo(root.resolve(name).apply { parentFile.mkdirs() }); continue }
            ZipInputStream(zip.inputStream().buffered()).use { z ->
                while (true) {
                    val e = z.nextEntry ?: break
                    val path = e.name.substringAfter('/')
                    if (e.isDirectory || path.isEmpty() || path.endsWith("README")) continue
                    val f = root.resolve(name).resolve(path).normalize()
                    check(f.startsWith(root)) { "bad path ${e.name}" }
                    f.parentFile.mkdirs()
                    f.outputStream().use { z.copyTo(it) }
                }
            }
        }
        root.resolve("version").writeText(models.get().values.joinToString(","))
    }
}

val fetchModels = tasks.register<FetchModels>("fetchModels") {
    models.put("https://alphacephei.com/vosk/models/vosk-model-small-hi-0.22.zip", "hi 7c50a10866889f0ac21d912c20537a055a597ed09fc1d3e5bcd798f9f0017e48")
    models.put("https://huggingface.co/Wespeaker/wespeaker-voxceleb-resnet34-LM/resolve/main/voxceleb_resnet34_LM.onnx", "voice/resnet34.onnx 7bb2f06e9df17cdf1ef14ee8a15ab08ed28e8d0ef5054ee135741560df2ec068")
    cache.set(gradle.gradleUserHomeDir.resolve("ram-models"))
}
androidComponents.onVariants { it.sources.assets?.addGeneratedSourceDirectory(fetchModels, FetchModels::out) }

dependencies {
    implementation(project(":core"))
    implementation(platform("androidx.compose:compose-bom:2025.11.01"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.9.4")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("com.alphacephei:vosk-android:0.3.75@aar")
    implementation("net.java.dev.jna:jna:5.18.1@aar")
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.32.0")

    testImplementation(kotlin("test-junit"))
    testImplementation("org.robolectric:robolectric:4.16")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("androidx.test:core-ktx:1.7.0")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test:rules:1.7.0")
    androidTestImplementation("androidx.test:core-ktx:1.7.0")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
}
