import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.dsl.CommonExtension
import com.android.build.api.dsl.LibraryExtension
import com.android.build.api.dsl.TestExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.api.tasks.testing.Test
import org.gradle.jvm.toolchain.JavaLanguageVersion
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension

private const val MINIMUM_ANDROID_API = 26
private const val COMPILE_ANDROID_API = 37

// Compose 1.13.1 AAR metadata requires the Android 17 minor SDK 37.1 (D075).
private const val COMPILE_ANDROID_MINOR_API = 1
private const val TARGET_ANDROID_API = 37
private const val JVM_TOOLCHAIN_VERSION = 21

/**
 * Reported, but never fatal: these fail an unchanged build whenever someone publishes a library (D084). Dependabot
 * proposes the updates instead, and CI verifies them.
 */
private val UPDATE_CHECKS = setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion")

class AndroidApplicationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("com.android.application")
        pluginManager.apply("sleep.quality")
        configureJavaToolchain()
        extensions.configure<ApplicationExtension> {
            configureCompileSdk()
            defaultConfig {
                minSdk = MINIMUM_ANDROID_API
                targetSdk = TARGET_ANDROID_API
                testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
            }
            compileOptions {
                sourceCompatibility = JavaVersion.VERSION_17
                targetCompatibility = JavaVersion.VERSION_17
            }
            testOptions.unitTests.isIncludeAndroidResources = true
            buildTypes.configureEach { isPseudoLocalesEnabled = name == "debug" }
            lint {
                warningsAsErrors = true
                checkDependencies = true
                error += setOf("NewApi", "MissingPermission", "UnspecifiedImmutableFlag")
                informational += UPDATE_CHECKS
            }
            buildFeatures.buildConfig = true
        }
        configureHostTests()
    }
}

class AndroidLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("com.android.library")
        pluginManager.apply("sleep.quality")
        configureJavaToolchain()
        extensions.configure<LibraryExtension> {
            configureCompileSdk()
            defaultConfig {
                minSdk = MINIMUM_ANDROID_API
                testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
            }
            compileOptions {
                sourceCompatibility = JavaVersion.VERSION_17
                targetCompatibility = JavaVersion.VERSION_17
            }
            testOptions.unitTests.isIncludeAndroidResources = true
            buildTypes.configureEach { isPseudoLocalesEnabled = name == "debug" }
            lint {
                warningsAsErrors = true
                checkDependencies = true
                error += setOf("NewApi", "MissingPermission", "UnspecifiedImmutableFlag")
                informational += UPDATE_CHECKS
            }
        }
        configureHostTests()
    }
}

class AndroidComposeApplicationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("sleep.android.application")
        pluginManager.apply("org.jetbrains.kotlin.plugin.compose")
        extensions.configure<ApplicationExtension> { buildFeatures.compose = true }
    }
}

class AndroidComposeLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("sleep.android.library")
        pluginManager.apply("org.jetbrains.kotlin.plugin.compose")
        extensions.configure<LibraryExtension> { buildFeatures.compose = true }
    }
}

class KotlinLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("java-library")
        pluginManager.apply("org.jetbrains.kotlin.jvm")
        pluginManager.apply("sleep.quality")
        configureJavaToolchain()
        extensions.configure<JavaPluginExtension> {
            sourceCompatibility = JavaVersion.VERSION_17
            targetCompatibility = JavaVersion.VERSION_17
        }
        extensions.configure<KotlinJvmProjectExtension> { compilerOptions.jvmTarget.set(JvmTarget.JVM_17) }
    }
}

class AndroidTestConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("com.android.test")
        pluginManager.apply("sleep.quality")
        configureJavaToolchain()
        extensions.configure<TestExtension> {
            configureCompileSdk()
            defaultConfig {
                minSdk = MINIMUM_ANDROID_API
                targetSdk = TARGET_ANDROID_API
                testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
            }
            compileOptions {
                sourceCompatibility = JavaVersion.VERSION_17
                targetCompatibility = JavaVersion.VERSION_17
            }
            targetProjectPath = ":app"
            experimentalProperties["android.experimental.self-instrumenting"] = true
            lint {
                warningsAsErrors = true
                informational += UPDATE_CHECKS
            }
        }
    }
}

// AGP 9.5.3 deprecates compileSdkVersion in favor of this block; targetSdk stays at the major level.
private fun CommonExtension.configureCompileSdk() {
    compileSdk {
        version = release(COMPILE_ANDROID_API) { minorApiLevel = COMPILE_ANDROID_MINOR_API }
    }
}

private fun Project.configureJavaToolchain() {
    extensions.configure<JavaPluginExtension> {
        toolchain.languageVersion.set(JavaLanguageVersion.of(JVM_TOOLCHAIN_VERSION))
    }
}

private fun Project.configureHostTests() {
    tasks.withType<Test>().configureEach {
        jvmArgs(
            "--add-opens=java.base/java.lang=ALL-UNNAMED",
            "--add-opens=java.base/java.util=ALL-UNNAMED",
            "--add-opens=java.base/java.io=ALL-UNNAMED",
            "--add-opens=java.base/java.net=ALL-UNNAMED",
            "--add-opens=java.base/java.security=ALL-UNNAMED",
            "--add-opens=java.base/java.text=ALL-UNNAMED",
            "--add-opens=java.base/jdk.internal.access=ALL-UNNAMED",
            "--add-opens=java.desktop/java.awt.font=ALL-UNNAMED",
            "--add-opens=jdk.compiler/com.sun.tools.javac.api=ALL-UNNAMED",
        )
    }
}
