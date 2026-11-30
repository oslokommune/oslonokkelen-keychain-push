package com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.config

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.core.Context
import com.github.ajalt.clikt.core.UsageError
import com.github.ajalt.clikt.parameters.options.default
import com.github.ajalt.clikt.parameters.options.option
import com.github.ajalt.clikt.parameters.options.required
import com.github.oslokommune.oslonokkelen.kpc.model.cli.config.ConfigurationHandle

class AddProfileCommand(private val configurationHandle: ConfigurationHandle) : CliktCommand(
    name = "add"
) {

    private val backendUri by option(
        "--backend-uri",
        help = "Oslonøkkelen backend http uri"
    ).default("https://oslonokkelen-backend-api.k8s.oslo.kommune.no")

    private val grpcUri by option(
        "--grpc-uri",
        help = "Oslonøkkelen backend grpc uri"
    ).default("https://oslonokkelen-backend-api.k8s.oslo.kommune.no")

    private val systemId by option("--system-id", help = "Your system id").required()

    private val apiSecret by option("--api-secret", help = "Your system's secret api key, for push API v2")

    private val clientId by option("--client-id", help = "Your API client's id, for push API v3")

    private val clientSecret by option("--client-secret", help = "Your API client's secret, for push API v3")

    override fun help(context: Context): String {
        return "Add new third party system profile, with an api secret for push API v2, an API client for v3, or both. " +
            "Get in touch with the Oslonøkkelen team to get them."
    }

    override fun run() {
        if ((clientId == null) != (clientSecret == null)) {
            throw UsageError("--client-id and --client-secret go together")
        }
        if (apiSecret == null && clientId == null) {
            throw UsageError("Give --api-secret for push API v2, --client-id and --client-secret for v3, or both")
        }

        echo("Adding profile for $systemId at $backendUri")

        configurationHandle.addProfile(
            systemId = systemId,
            apiSecret = apiSecret,
            backendUri = backendUri,
            grpcUri = grpcUri,
            clientId = clientId,
            clientSecret = clientSecret
        )
    }
}
