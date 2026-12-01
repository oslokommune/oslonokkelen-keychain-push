package com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.push

import com.charleskorn.kaml.Yaml
import com.github.ajalt.clikt.completion.CompletionCandidates
import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.core.Context
import com.github.ajalt.clikt.parameters.arguments.argument
import com.github.oslokommune.oslonokkelen.kpc.model.cli.cli.CliException
import com.github.oslokommune.oslonokkelen.kpc.model.cli.cli.CliOutput
import com.github.oslokommune.oslonokkelen.kpc.model.cli.cli.CliService
import com.github.oslokommune.oslonokkelen.kpc.model.cli.cli.apiVersionOption
import com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.show.printList
import com.github.oslokommune.oslonokkelen.kpc.model.cli.config.Configuration
import java.nio.file.Files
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

        val list = readList()
        val session = cliService.activeSession(api)

        when (session.apiVersion) {
            Configuration.ApiVersion.V2 -> session.withV2Client { pushClient ->
                pushClient.push(list.toV2())
                echo("Pushed list ${list.id}")
            }

            Configuration.ApiVersion.V3 -> session.withV3Client { pushClient ->
                val result = pushClient.pushList(list.id, list.toV3())
                echo(if (result.created) "Created list ${list.id}" else "Replaced list ${list.id}")
                out.printList(result.list)
            }
        }

        cliService.completionLists.addList(session.profile.id, list.id)
    }

    private fun readList(): ListFile {
        return try {
            val yaml = Files.readString(Paths.get(file), Charsets.UTF_8)
            Yaml.default.decodeFromString(ListFile.serializer(), yaml)
        } catch (ex: Exception) {
            throw CliException("Failed to read the list from $file: ${ex.message}", ex)
        }
    }
}
