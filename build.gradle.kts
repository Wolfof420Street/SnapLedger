plugins {
    // this is necessary to avoid the plugins to be loaded multiple times
    // in each subproject's classloader
    alias(libs.plugins.androidApplication) apply false
    alias(libs.plugins.androidMultiplatformLibrary) apply false
    alias(libs.plugins.composeMultiplatform) apply false
    alias(libs.plugins.composeCompiler) apply false
    alias(libs.plugins.detekt) apply false
    alias(libs.plugins.kotlinJvm) apply false
    alias(libs.plugins.kotlinMultiplatform) apply false
    alias(libs.plugins.kotlinSerialization) apply false
    alias(libs.plugins.kover) apply false
    alias(libs.plugins.ktor) apply false
    alias(libs.plugins.spotless)
    alias(libs.plugins.sqldelight) apply false
}

spotless {
    kotlin {
        target("**/*.kt")
        targetExclude(
            "**/build/**",
            "**/bin/**",
            "**/generated/**",
            "**/composeResources/**",
            "**/.gradle/**",
            "spotless/**",
        )
        ktlint(libs.versions.ktlint.get())
            .setEditorConfigPath(rootProject.file(".editorconfig"))
        licenseHeaderFile(rootProject.file("spotless/copyright.kt"))
    }
    kotlinGradle {
        target("**/*.kts")
        targetExclude(
            "**/build/**",
            "**/.gradle/**",
        )
        ktlint(libs.versions.ktlint.get())
            .setEditorConfigPath(rootProject.file(".editorconfig"))
    }
    format("xml") {
        target("**/*.xml")
        targetExclude(
            "**/build/**",
            "**/.idea/**",
            "**/.gradle/**",
            "**/composeResources/**",
            "spotless/**",
        )
        licenseHeaderFile(rootProject.file("spotless/copyright.xml"), "(<[^!?])")
    }
}

subprojects {
    apply(plugin = "io.gitlab.arturbosch.detekt")

    extensions.configure<io.gitlab.arturbosch.detekt.extensions.DetektExtension> {
        buildUponDefaultConfig = true
        allRules = false
        parallel = true
        config.setFrom(rootProject.files("config/detekt/detekt.yml"))
        source.setFrom(
            files(
                "src/commonMain/kotlin",
                "src/commonTest/kotlin",
                "src/androidMain/kotlin",
                "src/androidHostTest/kotlin",
                "src/androidDeviceTest/kotlin",
                "src/jvmMain/kotlin",
                "src/jvmTest/kotlin",
                "src/iosMain/kotlin",
                "src/iosTest/kotlin",
                "src/main/kotlin",
                "src/test/kotlin",
            ),
        )
    }

    tasks.withType<io.gitlab.arturbosch.detekt.Detekt>().configureEach {
        reports {
            html.required.set(true)
            html.outputLocation.set(layout.buildDirectory.file("reports/detekt/detekt.html"))
            sarif.required.set(true)
            sarif.outputLocation.set(layout.buildDirectory.file("reports/detekt/detekt.sarif"))
            xml.required.set(true)
            xml.outputLocation.set(layout.buildDirectory.file("reports/detekt/detekt.xml"))
            txt.required.set(false)
            md.required.set(false)
        }
    }
}

tasks.register<Copy>("installGitHooks") {
    description = "Copies Git hooks from scripts/git-hooks/ to .git/hooks/ with executable permissions."
    group = "git"
    from(layout.projectDirectory.dir("scripts/git-hooks"))
    into(layout.projectDirectory.dir(".git/hooks"))
    filePermissions {
        unix("rwxr-xr-x")
    }
}

val checkFileLength =
    tasks.register("checkFileLength") {
        description = "Fails if any Kotlin (.kt) file exceeds 300 lines."
        group = "verification"
        val ktFiles =
            fileTree(layout.projectDirectory) {
                include("**/*.kt")
                exclude("**/build/**", "**/bin/**", "**/.gradle/**", "**/generated/**", "spotless/**")
            }
        inputs.files(ktFiles)
        doLast {
            val maxLines = 300
            val violations =
                ktFiles.files.mapNotNull { file ->
                    val lineCount = file.readLines().size
                    if (lineCount > maxLines) "${file.path} ($lineCount lines)" else null
                }
            if (violations.isNotEmpty()) {
                throw GradleException(
                    "Kotlin files exceeding $maxLines lines:\n" + violations.joinToString("\n"),
                )
            }
        }
    }

subprojects {
    tasks.matching { it.name == "check" }.configureEach {
        dependsOn(checkFileLength)
    }
}
