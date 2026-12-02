package com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.events

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.core.Context
import com.github.ajalt.clikt.parameters.arguments.argument
import com.github.oslokommune.oslonokkelen.kpc.model.cli.cli.CliException
import com.github.oslokommune.oslonokkelen.kpc.model.cli.cli.CliOutput
import com.github.oslokommune.oslonokkelen.kpc.model.cli.cli.CliService
import com.github.oslokommune.oslonokkelen.kpc.model.cli.cli.CompletionLists
import com.github.oslokommune.oslonokkelen.kpc.model.cli.cli.apiVersionOption
import com.github.oslokommune.oslonokkelen.kpc.model.cli.config.Configuration

class EventsCommand(
    private val out: CliOutput,
    private val cliService: CliService
) : CliktCommand(
    name = "events"
) {

    private val id by argument("LIST_ID", help = "Id of the list", completionCandidates = CompletionLists.listIds)

    private val api by apiVersionOption()

    override fun help(context: Context): String {
        return "Show what has happened to a list, oldest first (push API v3 only)"
    }

    override fun run() {
        val session = cliService.activeSession(api)

        when (session.apiVersion) {
            Configuration.ApiVersion.V2 -> throw CliException("Push API v2 has no events, use a profile with push API v3")

            Configuration.ApiVersion.V3 -> session.withV3Client { pushClient ->
                val listEvents = pushClient.findListEvents(id) ?: throw CliException("The system has no list '$id'")

                if (listEvents.events.isNotEmpty()) {
                    out.table(caption = "Events of list $id") {
                        headers("Time", "Type", "Member", "Event")
                        for (event in listEvents.events) {
                            row(event.timestamp.toString(), event.type.value ?: "unknown", event.member?.toString() ?: "", event.title)
                        }
                    }
                } else {
                    echo("No events")
                }
            }
        }
    }
}
