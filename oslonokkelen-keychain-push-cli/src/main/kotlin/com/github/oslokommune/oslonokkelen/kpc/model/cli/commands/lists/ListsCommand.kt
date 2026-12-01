package com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.lists

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.core.Context
import com.github.oslokommune.oslonokkelen.kpc.model.cli.cli.CliOutput
import com.github.oslokommune.oslonokkelen.kpc.model.cli.cli.CliService
import com.github.oslokommune.oslonokkelen.kpc.model.cli.cli.apiVersionOption
import com.github.oslokommune.oslonokkelen.kpc.model.cli.config.Configuration

/**
 * Every list (v2: permission) of the system with its version. The versions of v2 and v3 are different numbers.
 */
class ListsCommand(
    private val out: CliOutput,
    private val cliService: CliService
) : CliktCommand(
    name = "lists"
) {

    private val api by apiVersionOption()

    override fun help(context: Context): String {
        return "List the lists your system has pushed, with their versions"
    }

    override fun run() {
        val session = cliService.activeSession(api)

        val entries = when (session.apiVersion) {
            Configuration.ApiVersion.V2 -> session.withV2Client { pushClient ->
                pushClient.index().entries.map { entry -> entry.id.id to entry.version.toLong() }
            }

            Configuration.ApiVersion.V3 -> session.withV3Client { pushClient ->
                pushClient.listLists().lists.map { entry -> entry.id to entry.version }
            }
        }

        cliService.completionLists.writeLists(session.profile.id, entries.map { (id, _) -> id })

        out.table(caption = "Lists (push API ${session.apiVersion.label})") {
            headers("Id", "Version")
            for ((id, version) in entries) {
                row(id, version.toString())
            }
        }
    }
}
