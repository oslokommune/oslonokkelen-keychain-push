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

    override fun help(context: Context): String {
        return "Write an html report of your system: its assets and what each opens, its lists, and each list's events and rules in a calendar with an event timeline (push API v3 only)"
    }

    override fun run() {
        val session = cliService.activeSession(Configuration.ApiVersion.V3)
        out.debug("Reading system and lists from ${session.profile.backendUri}")

        val report = session.withV3Client { pushClient ->
            pushClient.fetchReport(
                backendUri = session.profile.backendUri,
                generatedAt = Clock.System.now(),
                timeZone = TimeZone.of(REPORT_TIME_ZONE)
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
        echo("The report has the members' phone numbers and names, so keep it to yourself.")
    }

    private companion object {
        // Rules are in local time where the doors are, so events are shown in the same zone
        const val REPORT_TIME_ZONE = "Europe/Oslo"
    }
}
