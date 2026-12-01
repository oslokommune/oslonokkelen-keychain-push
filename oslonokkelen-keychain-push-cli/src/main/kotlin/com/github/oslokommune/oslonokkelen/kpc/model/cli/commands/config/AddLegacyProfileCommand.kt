package com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.config

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.core.Context
import com.github.ajalt.clikt.parameters.options.default
import com.github.ajalt.clikt.parameters.options.option
import com.github.ajalt.clikt.parameters.options.required
import com.github.oslokommune.oslonokkelen.kpc.model.cli.config.ConfigurationHandle

/**
 * Adds a profile with an api secret for push API v2, or gives an existing profile for the system one.
 */
class AddLegacyProfileCommand(private val configurationHandle: ConfigurationHandle) : CliktCommand(
    name = "add-legacy"
) {

    private val backendUri by option(
        "--backend-uri",
        help = "Oslonøkkelen backend http uri"
    ).default(AddProfileCommand.DEFAULT_BACKEND_URI)

    private val grpcUri by option(
        "--grpc-uri",
        help = "Oslonøkkelen backend grpc uri"
    ).default(AddProfileCommand.DEFAULT_BACKEND_URI)

    private val systemId by option("--system-id", help = "Your system id").required()

    private val apiSecret by option("--api-secret", help = "Your system's secret api key").required()

    override fun help(context: Context): String {
        return "Add a third party system profile with an api secret for the legacy push API v2. " +
            "Gives an existing profile for the system the api secret, next to its API client for v3. " +
            "Get in touch with the Oslonøkkelen team to get one."
    }

    override fun run() {
        val created = configurationHandle.addApiSecret(
            systemId = systemId,
            backendUri = backendUri,
            grpcUri = grpcUri,
            apiSecret = apiSecret
        )

        if (created) {
            echo("Added profile for $systemId at $backendUri using push API v2")
        } else {
            echo("The profile for $systemId at $backendUri now has an api secret for push API v2")
        }
    }
}
