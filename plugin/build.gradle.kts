import com.android.build.gradle.internal.tasks.factory.dependsOn
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.net.URI
import java.security.MessageDigest

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
}

val pluginPackageName = "technology.lse.godotscrcpy"
val pluginName = rootProject.name

val scrcpyVersion = "3.3.4"
val scrcpyServerArtifact = "https://github.com/Genymobile/scrcpy/releases/download/v$scrcpyVersion/scrcpy-server-v$scrcpyVersion"
val scrcpyServerDestination = file("${layout.buildDirectory.get()}/scrcpy/scrcpy-server-v$scrcpyVersion")
val scrcpyAssetsDir = file("${layout.buildDirectory.get()}/generated/scrcpyAssets")
val scrcpyAssetName = "scrcpy-server.jar"
val scrcpyExpectedSha256 = "8588238c9a5a00aa542906b6ec7e6d5541d9ffb9b5d0f6e1bc0e365e2303079e"

android {
    namespace = pluginPackageName
    compileSdk = 36

    defaultConfig {
        minSdk = 28
        manifestPlaceholders["godotPluginName"] = pluginName
        manifestPlaceholders["godotPluginPackageName"] = pluginPackageName
        buildConfigField("String", "GODOT_PLUGIN_NAME", "\"${pluginName}\"")
        setProperty("archivesBaseName", pluginName)
    }

    buildFeatures {
        buildConfig = true
    }

    sourceSets {
        getByName("main") {
            assets.srcDirs(files("${layout.buildDirectory.get()}/generated/scrcpyAssets"))
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    kotlin {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_21)
        }
    }
}

private fun sha256(file: File): String {
    val messageDigest = MessageDigest.getInstance("SHA-256")
    file.inputStream().use { input ->
        val buffer = ByteArray(8192)
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) {
                break
            } else {
                messageDigest.update(buffer, 0, read)
            }
        }
    }
    return messageDigest.digest().joinToString("") { "%02x".format(it) }
}

val downloadScrcpyServer = tasks.register("downloadScrcpyServer") {
    outputs.file(scrcpyServerDestination)
    doLast {
        scrcpyServerDestination.parentFile.mkdirs()

        if (!scrcpyServerDestination.exists()) {
            URI(scrcpyServerArtifact).toURL().openStream().use { input ->
                scrcpyServerDestination.outputStream().use { out ->
                    input.copyTo(out)
                }
            }
        }

        val got = sha256(scrcpyServerDestination)
        if (scrcpyExpectedSha256.isNotBlank() && !got.equals(scrcpyExpectedSha256, ignoreCase = true)) {
            scrcpyServerDestination.delete()
            throw GradleException("scrcpy-server SHA-256 mismatch. expected=$scrcpyExpectedSha256 got=$got")
        }
    }
}

val prepareScrcpyServerAsset = tasks.register("prepareScrcpyServerAsset") {
    dependsOn(downloadScrcpyServer)
    outputs.dir(scrcpyAssetsDir)

    doLast {
        scrcpyAssetsDir.mkdirs()
        copy {
            from(scrcpyServerDestination)
            into(scrcpyAssetsDir)
            rename { scrcpyAssetName }
        }
    }
}

tasks.matching { it.name == "preBuild" }.configureEach {
    dependsOn(prepareScrcpyServerAsset)
}

val copyDebugAARToExampleAddons by tasks.registering(Copy::class) {
    from("build/outputs/aar")
    include("$pluginName-debug.aar")
    into("example/addons/$pluginName/bin/debug")
}

val copyReleaseAARToExampleAddons by tasks.registering(Copy::class) {
    from("build/outputs/aar")
    include("$pluginName-release.aar")
    into("example/addons/$pluginName/bin/release")
}

val cleanExampleAddons by tasks.registering(Delete::class) {
    delete("example/addons/$pluginName")
}

val copyAddonsToExample by tasks.registering(Copy::class) {
    dependsOn(cleanExampleAddons)
    finalizedBy(copyDebugAARToExampleAddons)
    finalizedBy(copyReleaseAARToExampleAddons)
    from("src_godot")
    into("example/addons/$pluginName")
}

tasks.matching { it.name.startsWith("assemble") }.configureEach {
    finalizedBy(copyAddonsToExample)
}

tasks.named<Delete>("clean").apply {
    dependsOn(cleanExampleAddons)
}

dependencies {
    implementation(libs.godotengine.godot)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.dadb)
}
