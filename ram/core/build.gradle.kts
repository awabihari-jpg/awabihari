plugins { kotlin("jvm") }

kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }
java { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }

dependencies {
    // The app brings the Android builds of these; the same code runs here against the desktop ones.
    val desktop = listOf("com.alphacephei:vosk:0.3.45", "com.microsoft.onnxruntime:onnxruntime:1.32.0", "org.json:json:20250517")
    desktop.forEach { compileOnly(it); testImplementation(it) }
    testImplementation(kotlin("test"))
}

tasks.test {
    useJUnitPlatform()
    // tools/teach.sh passes ram.teach and ram.voice. -Pram.models=<dir> -Pram.recordings=<dir> also runs the listening check on real recordings.
    listOf("ram.models", "ram.recordings", "ram.teach", "ram.voice").forEach { k -> providers.gradleProperty(k).orNull?.let { systemProperty(k, it) } }
    maxHeapSize = "3g"
}
