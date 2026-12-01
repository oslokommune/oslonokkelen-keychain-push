import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar

plugins {
    id("keychain-push.kotlin-library")
    kotlin("plugin.serialization")
    application

    alias(libs.plugins.shadow)
    alias(libs.plugins.graalvm.buildtools)
}

description = "Oslonøkkelen - Keychain push client - Cli"

dependencies {
    implementation(projects.oslonokkelenKeychainPushClientKtor)
    implementation(projects.oslonokkelenKeychainPushClientV3Ktor)

    // Ktor logs through slf4j; the bom keeps its slf4j-api on 2.x so it matches the nop provider that silences it
    implementation(platform(libs.slf4j.bom))
    runtimeOnly(libs.slf4j.nop)

    implementation(libs.clikt)
    implementation(libs.ktor.client.cio)

    implementation(libs.kaml)
    implementation(libs.kotlinx.serialization.core)

    testRuntimeOnly(libs.slf4j.simple)
}

application {
    mainClass.set("com.github.oslokommune.oslonokkelen.kpc.model.cli.KeychainPushCliKt")
    // The same as Enable-Native-Access in the jar's manifest, for `./gradlew run`
    applicationDefaultJvmArgs = listOf("--enable-native-access=ALL-UNNAMED")
}

graalvmNative {
    binaries {
        getByName("main") {
            imageName.set("keychain-pusher")
            fallback.set(false)
            debug.set(false)
            sharedLibrary.set(false)
            buildArgs.add("--initialize-at-build-time=io.ktor,kotlinx,kotlin")
        }
    }
}

tasks {
    named<ShadowJar>("shadowJar") {
        archiveBaseName.set("keychain-pusher")
        archiveClassifier.set("")
        archiveVersion.set("")

        mergeServiceFiles()
        manifest {
            attributes(
                mapOf(
                    "Main-Class" to "com.github.oslokommune.oslonokkelen.kpc.model.cli.KeychainPushCliKt",
                    // Clikt's terminal library (Mordant) loads native code through JNA. Without this, JDK 22+ warns on
                    // every run, and later releases will block it.
                    "Enable-Native-Access" to "ALL-UNNAMED"
                )
            )
        }
    }
}
