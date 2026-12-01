package com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.delete

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.core.Context
import com.github.ajalt.clikt.parameters.options.option
import com.github.ajalt.clikt.parameters.options.required
import com.github.oslokommune.oslonokkelen.kpc.model.cli.cli.CliService
import com.github.oslokommune.oslonokkelen.kpc.model.cli.cli.CompletionLists
import com.github.oslokommune.oslonokkelen.kpc.model.cli.cli.apiVersionOption
import com.github.oslokommune.oslonokkelen.kpc.model.cli.config.Configuration
import com.github.oslokommune.oslonokkelen.push.PermissionListId

class DeleteCommand(
    private val cliService: CliService
) : CliktCommand(
    name = "delete"
) {

    private val id by option("--id", help = "Id of the list to delete", completionCandidates = CompletionLists.listIds).required()

    private val api by apiVersionOption()

    override fun help(context: Context): String {
        return "Delete a list, the keys of everyone on it and every invitation not yet used"
    }

    override fun run() {
        val session = cliService.activeSession(api)

        when (session.apiVersion) {
            Configuration.ApiVersion.V2 -> session.withV2Client { pushClient -> pushClient.delete(PermissionListId(id)) }
            Configuration.ApiVersion.V3 -> session.withV3Client { pushClient -> pushClient.deleteList(id) }
        }

        cliService.completionLists.removeList(session.profile.id, id)
        echo("Deleted list $id, if it existed")
    }
}
