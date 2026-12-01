package com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.sync

import com.charleskorn.kaml.Yaml
import com.github.ajalt.clikt.completion.CompletionCandidates
import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.core.Context
import com.github.ajalt.clikt.parameters.options.option
import com.github.ajalt.clikt.parameters.options.required
import com.github.oslokommune.oslonokkelen.kpc.model.cli.cli.CliException
import com.github.oslokommune.oslonokkelen.kpc.model.cli.cli.CliOutput
import com.github.oslokommune.oslonokkelen.kpc.model.cli.cli.CliService
import com.github.oslokommune.oslonokkelen.kpc.model.cli.cli.apiVersionOption
import com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.show.printList
import com.github.oslokommune.oslonokkelen.kpc.model.cli.config.Configuration
import java.nio.file.Files
import java.nio.file.Paths

class SyncCommand(
    private val out: CliOutput,
    private val cliService: CliService
) : CliktCommand(
    name = "sync"
) {

    private val file by option(
        "--file",
        help = "Yaml file containing the permission",
        completionCandidates = CompletionCandidates.Path
    ).required()

    private val api by apiVersionOption()

    override fun help(context: Context): String {
        return "Sync permission"
    }

    override fun run() {
        out.debug("Pushing $file")

        val model = readModel()
        val session = cliService.activeSession(api)

        when (session.apiVersion) {
            Configuration.ApiVersion.V2 -> session.withV2Client { pushClient ->
                pushClient.push(model.toV2())
            }

            Configuration.ApiVersion.V3 -> session.withV3Client { pushClient ->
                val result = pushClient.pushList(model.id, model.toV3())
                echo(if (result.created) "Created list ${model.id}" else "Replaced list ${model.id}")
                out.printList(result.list)
            }
        }

        cliService.completionLists.addList(session.profile.id, model.id)
    }

    private fun readModel(): PermissionModel {
        return try {
            val yaml = Files.readString(Paths.get(file), Charsets.UTF_8)
            Yaml.default.decodeFromString(PermissionModel.serializer(), yaml)
        } catch (ex: Exception) {
            throw CliException("Failed to read model from $file: ${ex.message}", ex)
        }
    }
}
