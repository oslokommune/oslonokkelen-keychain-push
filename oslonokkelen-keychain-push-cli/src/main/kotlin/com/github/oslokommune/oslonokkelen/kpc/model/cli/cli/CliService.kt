package com.github.oslokommune.oslonokkelen.kpc.model.cli.cli

import com.github.oslokommune.oslonokkelen.kpc.model.cli.config.Configuration
import com.github.oslokommune.oslonokkelen.kpc.model.cli.config.ConfigurationHandle
import com.github.oslokommune.oslonokkelen.push.OslonokkelenClientConfig
import com.github.oslokommune.oslonokkelen.push.OslonokkelenPushClient
import com.github.oslokommune.oslonokkelen.push.ktor.OslonokkelenPushKtorClient
import com.github.oslokommune.oslonokkelen.push.v3.OslonokkelenPushV3Client
import com.github.oslokommune.oslonokkelen.push.v3.PushV3ClientConfig
import com.github.oslokommune.oslonokkelen.push.v3.ktor.OslonokkelenPushV3KtorClient
import io.ktor.client.HttpClient
import kotlinx.coroutines.runBlocking
import java.net.URI

class CliService(
    private val configurationHandle: ConfigurationHandle,
    private val httpClient: HttpClient
) {

    val completionLists: CompletionLists
        get() = configurationHandle.completionLists

    /**
     * The active profile, and the push API version a command uses with it: [requested], or the profile's default.
     */
    fun activeSession(requested: Configuration.ApiVersion?): Session {
        val profile = activeProfile()
        return Session(profile, profile.resolveApiVersion(requested))
    }

    private fun activeProfile(): Configuration.Profile {
        val activeProfileId = configurationHandle.activeProfileId ?: throw CliException(
            """No profiles defined. 
            |See how you can add one by running 
            |
            |```
            |keychain-pusher config --help
            |```
            """.trimMargin()
        )

        return configurationHandle.requireProfile(activeProfileId)
    }

    inner class Session(val profile: Configuration.Profile, val apiVersion: Configuration.ApiVersion) {

        fun <R> withV2Client(block: suspend Session.(OslonokkelenPushClient) -> R): R {
            val client = OslonokkelenPushKtorClient(
                client = httpClient,
                config = OslonokkelenClientConfig(
                    baseUri = URI.create(profile.backendUri),
                    systemId = profile.systemId,
                    apiSecret = profile.apiSecret ?: throw CliException("The profile ${profile.id} has no api secret for push API v2")
                )
            )

            return runBlocking { block(this@Session, client) }
        }

        fun <R> withV3Client(block: suspend Session.(OslonokkelenPushV3Client) -> R): R {
            val client = OslonokkelenPushV3KtorClient(
                client = httpClient,
                config = PushV3ClientConfig(
                    baseUri = URI.create(profile.backendUri),
                    systemId = profile.systemId,
                    clientId = profile.clientId ?: throw CliException("The profile ${profile.id} has no API client for push API v3"),
                    clientSecret = profile.clientSecret ?: throw CliException("The profile ${profile.id} has no API client for push API v3")
                )
            )

            return runBlocking { block(this@Session, client) }
        }
    }
}
