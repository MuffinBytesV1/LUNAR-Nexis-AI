import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    kotlin("jvm") version "2.1.20"
    id("org.jetbrains.kotlin.plugin.compose") version "2.1.20"
    id("org.jetbrains.compose") version "1.7.3"
}

group = "com.muffinbytes.zarbai.desktop"
version = "1.0.0"

kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.9.0")
}

compose.desktop {
    application {
        mainClass = "com.muffinai.desktop.MainKt"

        nativeDistributions {
            targetFormats(TargetFormat.Exe, TargetFormat.Msi)
            packageName = "Zarb-AI"
            packageVersion = "1.0.0"
            description = "Zarb-AI — The Better Version Of Lunar · Runs alongside Lunar on Windows"
            vendor = "MuffinBytes"
            copyright = "© 2026 MuffinBytes"

            modules(
                "java.net.http",
                "java.desktop",
                "java.logging",
                "java.naming",
                "java.prefs",
                "jdk.crypto.ec",
            )

            windows {
                menuGroup = "Zarb-AI"
                shortcut = true
                perUserInstall = true
                dirChooser = true
                upgradeUuid = "c7f194b3-42a8-4e6f-9b21-3d8a7e5c219f"
                iconFile.set(project.file("src/main/resources/muffin_icon.ico"))
            }
        }
    }
}
