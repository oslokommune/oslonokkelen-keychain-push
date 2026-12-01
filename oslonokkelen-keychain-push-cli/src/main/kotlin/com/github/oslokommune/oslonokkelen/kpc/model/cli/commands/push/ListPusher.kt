package com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.push

import com.github.oslokommune.oslonokkelen.kpc.model.cli.cli.CliOutput
import com.github.oslokommune.oslonokkelen.kpc.model.cli.cli.CliService
import com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.show.printList
import com.github.oslokommune.oslonokkelen.kpc.model.cli.config.Configuration

/**
 * Pushes [list] with the session's API version, replacing everything about it, and prints what backend answered.
 * The list's id is remembered for tab completion.
 */
fun CliService.pushList(
    session: CliService.Session,
    list: ListFile,
    out: CliOutput,
    echo: (String) -> Unit
) {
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

    completionLists.addList(session.profile.id, list.id)
}
