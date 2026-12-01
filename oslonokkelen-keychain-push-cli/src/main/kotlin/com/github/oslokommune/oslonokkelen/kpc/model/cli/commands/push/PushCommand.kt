package com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.push

import com.github.ajalt.clikt.completion.CompletionCandidates
import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.core.Context
import com.github.ajalt.clikt.parameters.arguments.argument
import com.github.oslokommune.oslonokkelen.kpc.model.cli.cli.CliOutput
import com.github.oslokommune.oslonokkelen.kpc.model.cli.cli.CliService
import com.github.oslokommune.oslonokkelen.kpc.model.cli.cli.apiVersionOption
import java.nio.file.Paths

class PushCommand(
    private val out: CliOutput,
    private val cliService: CliService
) : CliktCommand(
    name = "push"
) {

    private val file by argument(
        "FILE",
        help = "Yaml file with the list: its id, title, description, links, rules and members",
        completionCandidates = CompletionCandidates.Path
    )

    private val api by apiVersionOption()

    override fun help(context: Context): String {
        return "Create a list or replace everything about it. Members left out lose their keys, and so do their guests."
    }

    override fun run() {
        out.debug("Pushing $file")

        val list = ListFile.read(Paths.get(file))
        val session = cliService.activeSession(api)

        cliService.pushList(session, list, out) { message -> echo(message) }
    }
}
