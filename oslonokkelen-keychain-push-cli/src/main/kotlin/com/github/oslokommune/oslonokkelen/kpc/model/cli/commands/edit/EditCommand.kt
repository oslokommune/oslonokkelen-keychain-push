package com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.edit

import com.github.ajalt.clikt.completion.CompletionCandidates
import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.core.Context
import com.github.ajalt.clikt.core.terminal
import com.github.ajalt.clikt.parameters.arguments.argument
import com.github.ajalt.clikt.parameters.arguments.optional
import com.github.ajalt.clikt.parameters.options.option
import com.github.oslokommune.oslonokkelen.kpc.model.cli.cli.CliException
import com.github.oslokommune.oslonokkelen.kpc.model.cli.cli.CliOutput
import com.github.oslokommune.oslonokkelen.kpc.model.cli.cli.CliService
import com.github.oslokommune.oslonokkelen.kpc.model.cli.cli.CompletionLists
import com.github.oslokommune.oslonokkelen.kpc.model.cli.cli.DataFolder
import com.github.oslokommune.oslonokkelen.kpc.model.cli.cli.apiVersionOption
import com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.push.ListFile
import com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.push.pushList
import com.github.oslokommune.oslonokkelen.kpc.model.cli.config.Configuration
import com.github.oslokommune.oslonokkelen.kpc.model.cli.time.DateTimeParser
import com.github.oslokommune.oslonokkelen.push.v3.PushList
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import java.nio.file.Files
import java.nio.file.Path
import kotlin.time.Clock

class EditCommand(
    private val out: CliOutput,
    private val cliService: CliService
) : CliktCommand(
    name = "edit"
) {

    private val file by argument(
        "FILE",
        help = "Yaml file to start from, and to save to. A bare name is in ./data, so booking-4711 is data/booking-4711.yaml. A file that doesn't exist yet starts a new list.",
        completionCandidates = CompletionCandidates.Path
    ).optional()

    private val listId by option(
        "--list",
        help = "Start from the list as it is in Oslonøkkelen now, with each member's status (push API v3). It is saved to FILE, or to data/<list id>.yaml.",
        completionCandidates = CompletionLists.listIds
    )

    private val api by apiVersionOption()

    override fun help(context: Context): String {
        return "Add and remove members of a list and choose who may invite guests, then save the list as yaml and push it"
    }

    override fun run() {
        if (!terminal.terminalInfo.inputInteractive) {
            throw CliException("edit asks questions, so it needs a terminal. Use push to push a list from a script.")
        }

        val prompter = TerminalPrompter(terminal)
        val path = file?.let { file -> DataFolder.listFile(file) }
        val remoteId = listId
        var session: CliService.Session? = null

        val editor = when {
            remoteId != null -> {
                val v3Session = cliService.activeSession(api)
                if (v3Session.apiVersion != Configuration.ApiVersion.V3) {
                    throw CliException("--list needs push API v3, since v2 can't tell the title and the rules of a list")
                }
                session = v3Session
                val state = v3Session.withV3Client { pushClient -> pushClient.findList(remoteId) }
                    ?: throw CliException("The system has no list '$remoteId'. Start a new one with: keychain-pusher edit $remoteId.yaml")
                cliService.completionLists.addList(v3Session.profile.id, remoteId)
                ListEditor(ListFile.from(state), state)
            }

            path != null && Files.exists(path) -> ListEditor(ListFile.read(path))

            else -> ListEditor(newList(prompter, path) ?: return)
        }
        val isNew = remoteId == null && (path == null || !Files.exists(path))

        val menu = MemberMenu(editor, prompter, out)
        if (menu.run() == MemberMenu.Outcome.QUIT) {
            echo("Quit without saving or pushing")
            return
        }

        menu.printChanges()
        val changes = editor.changes()
        val list = editor.result()

        val saved = save(prompter, list, path, isNew, changes.isEmpty)

        val pushed = if (remoteId != null && changes.isEmpty) {
            echo("Nothing to push")
            false
        } else {
            push(prompter, list, session)
        }

        if (!saved && !pushed && (isNew || !changes.isEmpty)) {
            echo("The changes were neither saved nor pushed")
        }
    }

    /**
     * Asks for what a list must have besides members: an id, a title and at least one rule. A description and links
     * are easier to add to the yaml file afterwards. Null when input ends.
     */
    private fun newList(prompter: Prompter, path: Path?): ListFile? {
        prompter.say("A new list${if (path != null) " for $path" else ""}. Members come after its id, title and rules; add a description and links to the yaml file afterwards.")

        val id = askRequired(prompter, "List id", default = path?.fileName?.toString()?.removeSuffix(".yaml")?.removeSuffix(".yml")) ?: return null
        val title = askRequired(prompter, "Title (shown in the app and the SMS, so no personal information)") ?: return null

        val rules = mutableListOf<PushList.Rule>()
        do {
            prompter.say("Rule ${rules.size + 1}: one asset from when until when, in local time where the door is")
            val asset = askRequired(prompter, "Asset id") ?: return null
            val from = askTime(prompter, "From") ?: return null
            val until = askTime(prompter, "Until") ?: return null
            rules.add(PushList.Rule(asset = asset, from = from, until = until))
        } while (prompter.confirm("Add another rule?", default = false) ?: return null)

        return ListFile(id = id, title = title, rules = rules, members = emptyList())
    }

    private fun askRequired(prompter: Prompter, question: String, default: String? = null): String? {
        while (true) {
            val answer = prompter.ask(question, default) ?: return null
            if (answer.isNotBlank()) {
                return answer
            }
        }
    }

    private fun askTime(prompter: Prompter, question: String): LocalDateTime? {
        while (true) {
            val answer = askRequired(prompter, "$question (like 2026-12-15T15:00 or now+2h)") ?: return null
            val parsed = parseTime(answer)
            if (parsed != null) {
                return parsed
            }
            prompter.say("Couldn't read '$answer' as a time")
        }
    }

    private fun parseTime(input: String): LocalDateTime? {
        // Whole minutes, so that `now+2h` and `now+4h` are exactly two hours apart
        val now = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).let { now -> LocalDateTime(now.date, LocalTime(now.hour, now.minute)) }
        return try {
            DateTimeParser.newParser(now).parse(input.replace(" ", ""))
        } catch (_: Exception) {
            try {
                LocalDateTime.parse(input)
            } catch (_: Exception) {
                null
            }
        }
    }

    /**
     * Saves to [path] when it was given, otherwise to `data/<list id>.yaml`. An existing file that started the editing
     * is only saved when the members changed. True when the list was saved.
     */
    private fun save(
        prompter: Prompter,
        list: ListFile,
        path: Path?,
        isNew: Boolean,
        unchanged: Boolean
    ): Boolean {
        if (path != null && unchanged && !isNew && listId == null) {
            return false
        }

        val target = path ?: DataFolder.resolve("${list.id}.yaml")
        // Only a file that didn't start the editing is replaced by something else
        val replaces = Files.exists(target) && (path == null || listId != null)
        if (prompter.confirm("Save to $target?${if (replaces) " It replaces the file that is there." else ""}", default = true) != true) {
            return false
        }

        list.write(target)
        echo("Saved $target")
        return true
    }

    /**
     * True when the list was pushed.
     */
    private fun push(prompter: Prompter, list: ListFile, started: CliService.Session?): Boolean {
        val session = started ?: try {
            cliService.activeSession(api)
        } catch (ex: CliException) {
            echo("Not pushing: ${ex.message}")
            return false
        }

        val question = "Push ${list.id} to ${session.profile.id} (${session.apiVersion.label})? It replaces the whole list."
        if (prompter.confirm(question, default = false) != true) {
            return false
        }

        cliService.pushList(session, list, out) { message -> echo(message) }
        return true
    }
}
