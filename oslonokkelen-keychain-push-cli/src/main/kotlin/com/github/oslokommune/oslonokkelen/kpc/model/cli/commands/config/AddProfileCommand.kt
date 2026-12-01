package com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.config

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.core.Context
import com.github.ajalt.clikt.parameters.options.default
import com.github.ajalt.clikt.parameters.options.option
import com.github.ajalt.clikt.parameters.options.required
import com.github.oslokommune.oslonokkelen.kpc.model.cli.config.ConfigurationHandle

/**
 * Adds a profile with an API client for push API v3, or gives an existing profile for the system one.
 */
class AddProfileCommand(private val configurationHandle: ConfigurationHandle) : CliktCommand(
    name = "add"
) {

    private val backendUri by option(
        "--backend-uri",
        help = "Oslonøkkelen backend http uri"
    ).default(DEFAULT_BACKEND_URI)

    private val systemId by option("--system-id", help = "Your system id").required()

    private val clientId by option("--client-id", help = "Your API client's id").required()

    private val clientSecret by option("--client-secret", help = "Your API client's secret").required()

    override fun help(context: Context): String {
        return "Add a third party system profile with an API client for push API v3. " +
            "Gives an existing profile for the system the API client, next to its api secret for v2. " +
            "Get in touch with the Oslonøkkelen team to get one."
    }

    override fun run() {
        val created = configurationHandle.addApiClient(
            systemId = systemId,
            backendUri = backendUri,
            clientId = clientId,
            clientSecret = clientSecret
        )

        if (created) {
            echo("Added profile for $systemId at $backendUri using push API v3")
        } else {
            echo("The profile for $systemId at $backendUri now uses the API client $clientId for push API v3")
        }
    }

    companion object {

        const val DEFAULT_BACKEND_URI = "https://api.prod.citykey.oslo.systems"
    }
}
