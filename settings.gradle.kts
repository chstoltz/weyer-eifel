pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        // Robolectric (nur für die Tests) ist 165 MB groß; Maven Central bremst wiederholte Abrufe aus dem Runner (Fehler 429).
        // Derselbe Inhalt liegt im Spiegel von Maven Central bei Google.
        maven("https://maven-central.storage-download.googleapis.com/maven2/") { content { includeGroup("org.robolectric") } }
        mavenCentral()
    }
}
rootProject.name = "weyer-eifel"
include(":app")
