package com.github.oslokommune.oslonokkelen.kpc.model.cli.cli

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.parameters.options.option
import com.github.ajalt.clikt.parameters.types.choice
import com.github.oslokommune.oslonokkelen.kpc.model.cli.config.Configuration

/**
 * `--api v2|v3`. Left out, a command uses v3 when the profile has an API client and v2 when it doesn't.
 */
fun CliktCommand.apiVersionOption() = option(
    "--api",
    help = "Push API version. Defaults to v3 when the profile has an API client, otherwise v2."
).choice(Configuration.ApiVersion.entries.associateBy { version -> version.label })
