package com.github.oslokommune.oslonokkelen.kpc.model.cli.cli

import com.github.oslokommune.oslonokkelen.kpc.model.cli.config.Configuration
import com.github.oslokommune.oslonokkelen.kpc.model.cli.config.ConfigurationHandle
import com.github.oslokommune.oslonokkelen.push.OslonokkelenClientConfig
import com.github.oslokommune.oslonokkelen.push.OslonokkelenClientException
import com.github.oslokommune.oslonokkelen.push.OslonokkelenPushClient
import com.github.oslokommune.oslonokkelen.push.ktor.OslonokkelenPushKtorClient
import com.github.oslokommune.oslonokkelen.push.v3.OslonokkelenPushV3Client
import com.github.oslokommune.oslonokkelen.push.v3.PushV3ClientConfig
import com.github.oslokommune.oslonokkelen.push.v3.PushV3Exception
import com.github.oslokommune.oslonokkelen.push.v3.ktor.OslonokkelenPushV3KtorClient
import io.ktor.client.HttpClient
import kotlinx.coroutines.runBlocking
import java.io.IOException
import java.net.URI
import java.nio.channels.UnresolvedAddressException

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

            return runReportingErrors { block(this@Session, client) }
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

            return runReportingErrors { block(this@Session, client) }
        }

        /**
         * Turns an error answer or an unreachable backend into a message instead of a stack trace.
         */
        private fun <R> runReportingErrors(block: suspend () -> R): R {
            return try {
                runBlocking { block() }
            } catch (ex: PushV3Exception) {
                throw CliException(ex.message ?: "Push API v3 answered with an error", ex)
            } catch (ex: OslonokkelenClientException) {
                throw CliException(ex.message ?: "Push API v2 answered with an error", ex)
            } catch (ex: IOException) {
                throw CliException("Couldn't reach ${profile.backendUri}: ${ex.message ?: ex::class.simpleName}", ex)
            } catch (ex: UnresolvedAddressException) {
                throw CliException("Couldn't resolve the host of ${profile.backendUri}", ex)
            }
        }
    }
}
