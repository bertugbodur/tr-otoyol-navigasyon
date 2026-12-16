// otoyol navigasyon: Android multimedya üniteleri için internetsiz navigasyon (MapLibre + Valhalla + Ferrostar).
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
        mavenCentral()
    }
}
rootProject.name = "otoyol-navigasyon"
include(":app")
