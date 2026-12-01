package com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.report

import com.github.ajalt.clikt.completion.CompletionCandidates
import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.core.Context
import com.github.ajalt.clikt.parameters.options.option
import com.github.oslokommune.oslonokkelen.kpc.model.cli.cli.CliException
import com.github.oslokommune.oslonokkelen.kpc.model.cli.cli.CliOutput
import com.github.oslokommune.oslonokkelen.kpc.model.cli.cli.CliService
import com.github.oslokommune.oslonokkelen.kpc.model.cli.cli.DataFolder
import com.github.oslokommune.oslonokkelen.kpc.model.cli.config.Configuration
import kotlinx.datetime.TimeZone
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Paths
import kotlin.time.Clock

class ReportCommand(
    private val out: CliOutput,
    private val cliService: CliService
) : CliktCommand(
    name = "report"
) {

    private val output by option(
        "--output",
        "-o",
        help = "Where to write the report. Defaults to data/keychain-report-<system id>.html.",
        completionCandidates = CompletionCandidates.Path
    )

    private val keystudioUri by option(
        "--keystudio-uri",
        help = "Where Keystudio is, for links from the report to the system and its lists there. Defaults to ${KeystudioLinks.PROD} for a profile in prod. A report of another environment has no links without it."
    )

    override fun help(context: Context): String {
        return "Write an html report of your system: what needs attention, the lists with who has joined and when they give access, each list's members, guests, rules and events, and the assets with what each opens (push API v3 only)"
    }

    override fun run() {
        val session = cliService.activeSession(Configuration.ApiVersion.V3)
        val keystudio = keystudioUri ?: KeystudioLinks.forBackend(session.profile.backendUri)
        if (keystudio != null && !keystudio.startsWith("https://") && !keystudio.startsWith("http://")) {
            throw CliException("--keystudio-uri has to start with https:// or http://, like ${KeystudioLinks.PROD}")
        }
        out.debug("Reading system and lists from ${session.profile.backendUri}")

        val report = session.withV3Client { pushClient ->
            pushClient.fetchReport(
                backendUri = session.profile.backendUri,
                generatedAt = Clock.System.now(),
                timeZone = TimeZone.of(REPORT_TIME_ZONE),
                keystudioUri = keystudio
            )
        }

        cliService.completionLists.writeLists(session.profile.id, report.lists.map { listReport -> listReport.list.id })

        val path = (output?.let { output -> Paths.get(output) } ?: DataFolder.resolve("keychain-report-${report.system.id}.html")).toAbsolutePath()
        try {
            Files.createDirectories(path.parent)
            Files.writeString(path, HtmlReport.render(report), Charsets.UTF_8)
        } catch (ex: IOException) {
            throw CliException("Failed to write the report to $path: ${ex.message}", ex)
        }

        echo("Wrote $path (${report.system.assets.size} assets, ${report.lists.size} lists)")
        echo("The report has the members' phone numbers, names and codes, so keep it to yourself.")
        if (keystudio == null) {
            echo("It has no links to Keystudio: give --keystudio-uri for another environment than prod.")
        }
    }

    private companion object {
        // Rules are in local time where the doors are, so events are shown in the same zone
        const val REPORT_TIME_ZONE = "Europe/Oslo"
    }
}
