package com.github.oslokommune.oslonokkelen.kpc.model.cli.cli

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.parameters.options.option
import com.github.ajalt.clikt.parameters.types.choice
import com.github.oslokommune.oslonokkelen.kpc.model.cli.config.Configuration

fun CliktCommand.apiVersionOption() = option(
    "--api",
    help = "Push API version. Defaults to v3 when the profile has an API client, otherwise v2."
).choice(Configuration.ApiVersion.entries.associateBy { version -> version.label })
