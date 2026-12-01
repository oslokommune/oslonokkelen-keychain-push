package com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.edit

import com.github.ajalt.mordant.terminal.StringPrompt
import com.github.ajalt.mordant.terminal.Terminal
import com.github.ajalt.mordant.terminal.YesNoPrompt

/**
 * Questions for the person at the terminal. Each answer is null once input has ended (ctrl-d).
 */
interface Prompter {

    /**
     * An empty answer is [default], or an empty string when there is none.
     */
    fun ask(question: String, default: String? = null): String?

    fun confirm(question: String, default: Boolean): Boolean?

    fun say(message: String)
}

class TerminalPrompter(private val terminal: Terminal) : Prompter {

    override fun ask(question: String, default: String?): String? {
        return StringPrompt(question, terminal, default = default, showDefault = default != null)
            .ask()
            ?.trim()
    }

    override fun confirm(question: String, default: Boolean): Boolean? {
        return YesNoPrompt(question, terminal, default = default).ask()
    }

    override fun say(message: String) {
        terminal.println(message)
    }
}
