// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.test) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.dokka) apply false
}

tasks.register<Exec>("validateAndroidMarkdown") {
    group = "documentation"
    description = "Validate Android Markdown local links and heading anchors."
    workingDir(rootDir)
    commandLine("node", "tools/validate_markdown.mjs", ".")
}

tasks.register<Exec>("testAndroidMarkdownValidator") {
    group = "verification"
    description = "Run focused tests for the Android Markdown validator."
    workingDir(rootDir)
    commandLine("node", "--test", "tools/validate_markdown.test.mjs")
}

tasks.register("androidDocs") {
    group = "documentation"
    description = "Validate Android Markdown and generate Android Dokka HTML."
    dependsOn(
        "testAndroidMarkdownValidator",
        "validateAndroidMarkdown",
        ":app:dokkaGeneratePublicationHtml"
    )
}
