package com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.config

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.core.Context
import com.github.ajalt.clikt.parameters.options.option
import com.github.ajalt.clikt.parameters.options.required
import com.github.oslokommune.oslonokkelen.kpc.model.cli.cli.CliException
import com.github.oslokommune.oslonokkelen.kpc.model.cli.config.ConfigurationHandle

/**
 * Gives the active profile an API client, so it can use push API v3 next to v2.
 */
class SetApiClientCommand(private val configurationHandle: ConfigurationHandle) : CliktCommand(
    name = "set-api-client"
) {

    private val clientId by option("--client-id", help = "Your API client's id").required()

    private val clientSecret by option("--client-secret", help = "Your API client's secret").required()

    override fun help(context: Context): String {
        return "Give the active profile an API client for push API v3. Commands then use v3 unless given --api v2."
    }

    override fun run() {
        val profileId = configurationHandle.activeProfileId ?: throw CliException("No active profile. Add one with `keychain-pusher config add`.")

        configurationHandle.setApiClient(profileId, clientId, clientSecret)
        echo("The profile $profileId now uses the API client $clientId for push API v3")
    }
}
