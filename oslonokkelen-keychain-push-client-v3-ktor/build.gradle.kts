plugins {
    id("keychain-push.kotlin-library")
    id("keychain-push.publishing")
    // Also listed here so JitPack sees it and doesn't inject its own copy
    id("maven-publish")
}

description = "Oslonøkkelen - Keychain push client - v3 - Ktor"

dependencies {
    api(projects.oslonokkelenKeychainPushClientV3)

    api(libs.ktor.client.core)
    api(libs.ktor.http) {
        because("Intellij doesn't seem to resolve this transitive dependency on its own")
    }

    testImplementation(libs.ktor.client.mock)
    testImplementation(libs.kotlinx.coroutines.test)
}
