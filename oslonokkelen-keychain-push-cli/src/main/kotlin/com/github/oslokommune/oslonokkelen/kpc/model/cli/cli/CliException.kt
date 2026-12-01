package com.github.oslokommune.oslonokkelen.kpc.model.cli.cli

import com.github.ajalt.clikt.core.CliktError

/**
 * Something the user can act on. Clikt prints the message as `Error: …` and exits with 1, without a stack trace.
 */
class CliException(message: String, cause: Exception? = null) : CliktError(message, cause)
