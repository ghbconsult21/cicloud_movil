import java.util.Properties

plugins {
    // this is necessary to avoid the plugins to be loaded multiple times
    // in each subproject's classloader
    alias(libs.plugins.androidApplication) apply false
    alias(libs.plugins.androidLibrary) apply false
    alias(libs.plugins.composeMultiplatform) apply false
    alias(libs.plugins.composeCompiler) apply false
    alias(libs.plugins.kotlinMultiplatform) apply false
    alias(libs.plugins.sonarqube)
}

val localProps = Properties().apply {
    val localPropsFile = rootProject.file("local.properties")
    if (localPropsFile.exists()) {
        localPropsFile.inputStream().use { load(it) }
    }
}

sonar {
    properties {
        property("sonar.projectKey", "Cicloud_Movil")
        property("sonar.projectName", "Cicloud_Movil")
        property(
            "sonar.host.url",
            localProps.getProperty("SONAR_HOST_URL")
                ?: System.getenv("SONAR_HOST_URL")
                ?: "http://localhost:9000"
        )
        val sonarToken = localProps.getProperty("SONAR_TOKEN") ?: System.getenv("SONAR_TOKEN")
        if (!sonarToken.isNullOrBlank()) {
            property("sonar.token", sonarToken)
        }
        property("sonar.sourceEncoding", "UTF-8")
        property("sonar.exclusions", "**/build/**,**/iosApp/Pods/**")
    }
}
