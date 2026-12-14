import java.util.Properties
import java.io.File
import org.gradle.api.tasks.Exec
import org.gradle.testing.jacoco.tasks.JacocoCoverageVerification
import org.gradle.testing.jacoco.tasks.JacocoReport

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    id("jacoco")
}

jacoco {
    toolVersion = "0.8.13"
}

val signingPropertiesPath = providers.environmentVariable("APP_RELEASE_SIGNING_PROPERTIES_FILE").orNull
val signingProperties = Properties()
if (signingPropertiesPath != null) {
    val signingPropertiesFile = File(signingPropertiesPath)
    if (!signingPropertiesFile.isAbsolute || !signingPropertiesFile.isFile) {
        throw GradleException("APP_RELEASE_SIGNING_PROPERTIES_FILE must point to an existing external file.")
    }
    signingPropertiesFile.inputStream().use(signingProperties::load)
    val requiredSigningKeys = listOf("storeFile", "storePassword", "keyAlias", "keyPassword")
    val missingSigningKeys = requiredSigningKeys.filter { signingProperties.getProperty(it).isNullOrBlank() }
    if (missingSigningKeys.isNotEmpty()) {
        throw GradleException("The external release signing file is missing required keys.")
    }
    val keystore = File(signingProperties.getProperty("storeFile"))
    if (!keystore.isAbsolute || !keystore.isFile) {
        throw GradleException("The release keystore must exist outside the repository.")
    }
}

android {
    namespace = "com.example.appcarab"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.appcarab"
        minSdk = 33
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        val apiBaseUrl = providers.gradleProperty("apiBaseUrl").orElse("http://127.0.0.1:8081/api/v1/").get()
        buildConfigField("String", "API_BASE_URL", "\"$apiBaseUrl\"")
    }

    buildTypes {
        debug {
            enableUnitTestCoverage = true
            enableAndroidTestCoverage = true
        }
        release {
            if (signingPropertiesPath != null) {
                signingConfig = signingConfigs.create("release") {
                    storeFile = File(signingProperties.getProperty("storeFile"))
                    storePassword = signingProperties.getProperty("storePassword")
                    keyAlias = signingProperties.getProperty("keyAlias")
                    keyPassword = signingProperties.getProperty("keyPassword")
                }
            }
            optimization {
                enable = false
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    // El idioma se elige dentro de la app: el bundle debe incluir todas las traducciones.
    bundle {
        language {
            enableSplit = false
        }
    }
}

val jacocoDebugUnitTestReport = tasks.register<JacocoReport>("jacocoDebugUnitTestReport") {
    dependsOn("testDebugUnitTest")
    reports {
        xml.required = true
        html.required = true
        csv.required = false
    }

    val exclusions = listOf(
        "**/R.class",
        "**/R$*.class",
        "**/BuildConfig.*",
        "**/Manifest*.*",
        "**/*_Factory.*",
        "**/*_MembersInjector.*",
        "**/Dagger*.*",
        "**/*Hilt*.*",
    )
    val kotlinClasses = fileTree(layout.buildDirectory.dir("intermediates/built_in_kotlinc/debug/compileDebugKotlin/classes")) {
        exclude(exclusions)
    }
    val javaClasses = fileTree(layout.buildDirectory.dir("intermediates/javac/debug/compileDebugJavaWithJavac/classes")) {
        exclude(exclusions)
    }
    classDirectories.setFrom(files(kotlinClasses, javaClasses))
    sourceDirectories.setFrom(files("src/main/java"))
    executionData.setFrom(fileTree(layout.buildDirectory) {
        include("outputs/unit_test_code_coverage/debugUnitTest/testDebugUnitTest.exec")
        include("jacoco/testDebugUnitTest.exec")
    })
}

val coreLogicIncludes = listOf(
    "**/UsuarioRepository*.class",
    "**/ValidadoresFormulario*.class",
    "**/ResumenLocal*.class",
    "**/GeneradorTriviaPdf*.class",
    "**/ApiRestRepository*.class",
    "**/OpenLibraryRepository*.class",
    "**/OpenLibraryVistaModelo*.class",
    "**/SesionRemotaVistaModeloKt.class",
    "**/AulaRepository*.class",
)
val coreLogicKotlinClasses = fileTree(layout.buildDirectory.dir("intermediates/built_in_kotlinc/debug/compileDebugKotlin/classes")) {
    include(coreLogicIncludes)
}
val coreLogicJavaClasses = fileTree(layout.buildDirectory.dir("intermediates/javac/debug/compileDebugJavaWithJavac/classes")) {
    include(coreLogicIncludes)
}

tasks.register<JacocoReport>("jacocoCoreLogicReport") {
    group = "verification"
    description = "Reports JVM coverage for app domain logic, excluding Compose and generated Android/Room code."
    dependsOn("testDebugUnitTest")
    classDirectories.setFrom(files(coreLogicKotlinClasses, coreLogicJavaClasses))
    sourceDirectories.setFrom(files("src/main/java"))
    executionData.setFrom(fileTree(layout.buildDirectory) {
        include("outputs/unit_test_code_coverage/debugUnitTest/testDebugUnitTest.exec")
    })
    reports {
        xml.required = true
        html.required = true
        csv.required = false
    }
}

tasks.register<JacocoCoverageVerification>("jacocoCoreLogicCoverageVerification") {
    group = "verification"
    description = "Verifies at least 80% line coverage for the explicitly scoped app domain logic."
    dependsOn("testDebugUnitTest")
    classDirectories.setFrom(files(coreLogicKotlinClasses, coreLogicJavaClasses))
    sourceDirectories.setFrom(files("src/main/java"))
    executionData.setFrom(fileTree(layout.buildDirectory) {
        include("outputs/unit_test_code_coverage/debugUnitTest/testDebugUnitTest.exec")
    })
    violationRules {
        rule {
            limit {
                counter = "LINE"
                value = "COVEREDRATIO"
                minimum = "0.80".toBigDecimal()
            }
        }
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.compose.runtime)
    implementation(libs.androidx.compose.material3)
    implementation("androidx.compose.material:material-icons-extended")
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.pdfbox.android)
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.okhttp)
    implementation(libs.androidx.work.runtime.ktx)


    // Biblioteca principal de Room.
    implementation("androidx.room:room-runtime:2.8.5") // Permite administrar una base de datos SQLite en Android.

    // Extensiones de Room para trabajar con Kotlin.
    implementation("androidx.room:room-ktx:2.8.5")
    implementation(libs.material) // Proporciona integración con corrutinas

    // Para generar automáticamente código adicional durante la compilación
    ksp("androidx.room:room-compiler:2.8.5")

    testImplementation(libs.junit)
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}

// The emulator reaches the host through adb reverse. Run this after installDebug so
// Android Studio's Run action also prepares the API port without a manual command.
val localProperties = rootProject.file("local.properties")
val localSdkPath = if (localProperties.exists()) {
    Properties().apply { localProperties.inputStream().use(::load) }.getProperty("sdk.dir")
} else {
    null
}
val androidSdkPath = providers.environmentVariable("ANDROID_SDK_ROOT").orNull
    ?: providers.environmentVariable("ANDROID_HOME").orNull
    ?: localSdkPath
val adbName = if (System.getProperty("os.name").startsWith("Windows", ignoreCase = true)) "adb.exe" else "adb"
val adbExecutable = androidSdkPath?.let { "$it/platform-tools/$adbName" }
val adbSerial = providers.environmentVariable("ANDROID_SERIAL").orNull

val prepareApiPortForwarding = tasks.register<Exec>("prepareApiPortForwarding") {
    group = "installation"
    description = "Forwards the backend port to connected Android devices."
    if (adbExecutable == null) {
        commandLine("adb", "reverse", "tcp:8081", "tcp:8081")
    } else if (adbSerial.isNullOrBlank()) {
        commandLine(adbExecutable, "reverse", "tcp:8081", "tcp:8081")
    } else {
        commandLine(adbExecutable, "-s", adbSerial, "reverse", "tcp:8081", "tcp:8081")
    }
    isIgnoreExitValue = true
}

tasks.configureEach {
    if (name == "installDebug") finalizedBy(prepareApiPortForwarding)
}
