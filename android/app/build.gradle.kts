import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.api.file.RegularFileProperty
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("io.github.takahirom.roborazzi")
}

// The iOS project is the single source of truth for the version, the service catalog and the artwork.
val iosRoot = rootProject.projectDir.resolve("..")
val projectYml = iosRoot.resolve("project.yml").readText()
fun ymlValue(key: String) = Regex("""$key:\s*"?([^"\n]+)"?""").find(projectYml)!!.groupValues[1].trim()

val signing = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

android {
    namespace = "com.subkeeper.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.subkeeper.app"
        minSdk = 26
        targetSdk = 35
        versionName = ymlValue("MARKETING_VERSION")
        versionCode = ymlValue("CURRENT_PROJECT_VERSION").toInt()
    }

    signingConfigs {
        if (signing.isNotEmpty()) {
            create("release") {
                storeFile = rootProject.file(signing.getProperty("storeFile"))
                storePassword = signing.getProperty("storePassword")
                keyAlias = signing.getProperty("keyAlias")
                keyPassword = signing.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Without the real key (e.g. CI before the secrets are set) sign with the debug key, so the
            // minified build can still be installed and launch-tested. Such an APK is never published.
            signingConfig = signingConfigs.getByName(if (signing.isNotEmpty()) "release" else "debug")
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
    packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}" }
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            // Screenshots go through the real GPU pipeline, otherwise blur and shaders are skipped.
            all {
                it.systemProperty("robolectric.pixelCopyRenderMode", "hardware")
                // The pages and the films take about as long as each other.
                it.maxParallelForks = 2
            }
        }
    }
}

/** Copies card faces and brand logos from the asset catalog and turns ServiceTemplate.swift into JSON. */
abstract class SharedAssetsTask : DefaultTask() {
    @get:InputDirectory @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val catalog: DirectoryProperty

    @get:InputFile @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val templates: RegularFileProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun run() {
        val out = outputDir.get().asFile
        out.deleteRecursively()
        val cards = out.resolve("cards").apply { mkdirs() }
        val logos = out.resolve("logos").apply { mkdirs() }
        catalog.get().asFile.listFiles()!!.filter { it.name.endsWith(".imageset") }.forEach { set ->
            val base = set.name.removeSuffix(".imageset")
            // Decoding looks at the content, so photos saved as JPEG can keep the .png name used for lookups.
            val png = set.listFiles()!!.filter { it.extension == "png" || it.extension == "jpg" }.maxByOrNull { it.length() } ?: return@forEach
            when {
                base.startsWith("card-") -> png.copyTo(cards.resolve(base.removePrefix("card-") + ".png"))
                base.startsWith("logo-") -> png.copyTo(logos.resolve(base.removePrefix("logo-") + ".png"))
            }
        }

        val groups = mapOf(
            "ServiceTemplate.chinaGroup" to "CN", "ServiceTemplate.usGroup" to "US",
            "ServiceTemplate.usAutoGroup" to "US-auto", "ServiceTemplate.usHealthGroup" to "US-health",
        )
        val line = Regex("""^\s*ServiceTemplate\("((?:[^"\\]|\\.)*)",\s*([0-9.]+),\s*"([A-Z]{3})"(?:,\s*\.(day|week|month|year))?(?:,\s*count:\s*(\d+))?,\s*category:\s*\.(\w+),\s*icon:\s*"([^"]*)",\s*color:\s*"([^"]*)"(?:,\s*url:\s*"([^"]*)")?(?:,\s*group:\s*("[^"]*"|ServiceTemplate\.\w+))?\),?\s*$""")
        fun esc(s: String) = s.replace("\\", "\\\\").replace("\"", "\\\"")
        val items = templates.get().asFile.readLines().filter { it.trimStart().startsWith("ServiceTemplate(\"") }.map { raw ->
            val m = line.matchEntire(raw) ?: error("Unparsed template line: $raw")
            val g = m.groupValues
            val group = g[10].let { if (it.startsWith("\"")) it.trim('"') else groups[it] ?: "" }
            """{"name":"${esc(g[1].replace("\\\"", "\""))}","price":${g[2]},"currency":"${g[3]}","unit":"${g[4].ifEmpty { "month" }}","count":${g[5].ifEmpty { "1" }},"category":"${g[6]}","icon":"${esc(g[7])}","color":"${g[8]}","url":"${esc(g[9])}","group":"${esc(group)}"}"""
        }
        check(items.size > 200) { "Only ${items.size} templates parsed" }
        out.resolve("templates.json").writeText(items.joinToString(",\n", "[\n", "\n]\n"))
    }
}

val sharedAssets = tasks.register<SharedAssetsTask>("generateSharedAssets") {
    catalog.set(iosRoot.resolve("SubKeeper/Assets.xcassets"))
    templates.set(iosRoot.resolve("SubKeeper/Models/ServiceTemplate.swift"))
    outputDir.set(layout.buildDirectory.dir("generated/sharedAssets"))
}

androidComponents {
    onVariants { variant ->
        variant.sources.assets?.addGeneratedSourceDirectory(sharedAssets, SharedAssetsTask::outputDir)
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.04.01")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.core:core-splashscreen:1.0.1")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    debugImplementation("androidx.compose.ui:ui-tooling")
    implementation("androidx.compose.ui:ui-tooling-preview")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.43.0")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.43.0")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
