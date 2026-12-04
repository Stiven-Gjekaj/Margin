import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.android.test) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.room) apply false
    alias(libs.plugins.baselineprofile) apply false
    alias(libs.plugins.ktlint)
}

subprojects {
    apply(plugin = "org.jlleitschuh.gradle.ktlint")
    configure<org.jlleitschuh.gradle.ktlint.KtlintExtension> {
        version.set("1.8.0")
        filter { exclude { it.file.path.contains("/build/") } }
    }

    // All modules compile for Java 17 bytecode. The JDK that runs Gradle can be newer.
    tasks.withType<KotlinCompilationTask<*>>().configureEach {
        compilerOptions {
            if (this is org.jetbrains.kotlin.gradle.dsl.KotlinJvmCompilerOptions) {
                jvmTarget.set(JvmTarget.JVM_17)
            }
        }
    }
    // Some modules have no unit tests yet. That is not a fault.
    tasks.withType<Test>().configureEach { failOnNoDiscoveredTests.set(false) }
    tasks.withType<JavaCompile>().configureEach {
        sourceCompatibility = "17"
        targetCompatibility = "17"
    }
}

/*
 * Colors, fonts and corner radii come from :core:theme only.
 * This check fails the build when a Kotlin file in another module hard-codes one.
 * Put "theme-guard: allow" in a comment on a line to accept that line.
 */
val themeGuardSources = fileTree(rootDir) {
    include("**/src/main/**/*.kt")
    exclude("core/theme/**", "**/build/**")
}
val checkThemeTokens by tasks.registering {
    group = "verification"
    description = "Fails when code outside :core:theme hard-codes a color, a font or a corner radius."
    inputs.files(themeGuardSources)
    val root = rootDir
    doLast {
        val rules = listOf(
            Regex("""\bColor\(\s*0x""") to "a hex color",
            Regex("""\bColor\(\s*(red\s*=|[0-9.]+f?\s*,)""") to "an RGB color",
            Regex("""\bColor\.(Red|Blue|Green|White|Black|Gray|Yellow|Cyan|Magenta|DarkGray|LightGray)\b""") to "a named color",
            Regex("""\bFontFamily\.(Serif|SansSerif|Monospace|Cursive|Default)\b""") to "a fixed font family",
            Regex("""\bFontFamily\(""") to "a font family",
            Regex("""\b(RoundedCornerShape|CutCornerShape)\(""") to "a corner shape",
            Regex("""fontSize\s*=\s*[0-9.]+\.sp""") to "a fixed font size"
        )
        val faults = mutableListOf<String>()
        inputs.files.forEach { file ->
            file.readLines().forEachIndexed { i, line ->
                if ("theme-guard: allow" in line ||
                    line.trimStart().startsWith("//") ||
                    line.trimStart().startsWith("*")
                ) {
                    return@forEachIndexed
                }
                rules.forEach { (regex, what) ->
                    if (regex.containsMatchIn(line)) faults += "${file.relativeTo(root)}:${i + 1}: $what. Use a theme token."
                }
            }
        }
        if (faults.isNotEmpty()) throw GradleException("Hard-coded theme values:\n" + faults.joinToString("\n"))
    }
}
tasks.register("check") { dependsOn(checkThemeTokens) }
