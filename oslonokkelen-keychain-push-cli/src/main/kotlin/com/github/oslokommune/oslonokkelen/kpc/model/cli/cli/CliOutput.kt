package com.github.oslokommune.oslonokkelen.kpc.model.cli.cli

import com.github.ajalt.mordant.rendering.BorderType
import com.github.ajalt.mordant.rendering.OverflowWrap
import com.github.ajalt.mordant.rendering.TextAlign
import com.github.ajalt.mordant.rendering.TextColors.gray
import com.github.ajalt.mordant.rendering.TextStyles
import com.github.ajalt.mordant.rendering.Whitespace
import com.github.ajalt.mordant.table.Borders
import com.github.ajalt.mordant.terminal.Terminal
import com.github.ajalt.mordant.widgets.HorizontalRule
import com.github.ajalt.mordant.widgets.Text
import com.github.ajalt.mordant.table.table as mordantTable

/**
 * Writes what commands print, drawn the way cli-studio draws it: titles and sections as rules, and tables with a bold
 * header and lines between the columns.
 */
class CliOutput {

    // Piped output gets a width that never wraps a table row
    private val terminal by lazy { Terminal(nonInteractiveWidth = NON_INTERACTIVE_WIDTH) }

    fun stderr(str: String) {
        System.err.println(str)
    }

    fun keyValues(block: KeyValuesDsl.() -> Unit) {
        val dsl = KeyValuesDsl()
        block(dsl)
        dsl.print()
    }

    class KeyValuesDsl {

        private val entries = mutableListOf<Pair<String, String>>()

        fun add(key: String, value: String) {
            entries.add("$key:" to value)
        }

        fun print() {
            val keyWidth = entries.maxOfOrNull { (key, _) -> key.length } ?: 0

            for ((key, value) in entries) {
                println(key.padEnd(keyWidth + 2) + value)
            }
        }
    }

    /**
     * A table with a bold header, below [caption] when it is given. In a terminal, columns that don't fit are wrapped
     * between words to the terminal's width; piped output is never wrapped, so each row stays on one line.
     */
    fun table(caption: String? = null, block: TableDsl.() -> Unit) {
        val dsl = TableDsl()
        block(dsl)

        if (caption != null) {
            header(caption, level = 2)
        }

        val widget = mordantTable {
            borderType = BorderType.SQUARE
            tableBorders = Borders.NONE
            // Column dividers only, plus a line below the header
            cellBorders = Borders.LEFT_RIGHT
            align = TextAlign.LEFT
            // Wrap between words when the table is wider than the terminal; never cut a value short
            whitespace = Whitespace.NORMAL
            overflowWrap = OverflowWrap.NORMAL
            header {
                style = TextStyles.bold.style
                cellBorders = Borders.LEFT_RIGHT_BOTTOM
                rowFrom(dsl.headers)
            }
            body {
                for (row in dsl.rows) {
                    rowFrom(row)
                }
            }
        }

        // A table that can't fit even with every column wrapped would have values cut short, so it is printed at full
        // width instead and the terminal wraps the lines.
        val available = terminal.size.width
        val width = if (widget.measure(terminal, available).min > available) NON_INTERACTIVE_WIDTH else available
        terminal.println(widget.render(terminal, width))
    }

    class TableDsl {

        internal val headers = mutableListOf<String>()
        internal val rows = mutableListOf<List<String>>()

        fun headers(vararg names: String) {
            headers.clear()
            headers.addAll(names)
        }

        fun row(vararg values: String) {
            rows.add(values.toList())
        }
    }

    /**
     * A title (level 1, followed by a heavy rule) or a section within a command's output (followed by a light rule).
     */
    fun header(text: String, level: Int = 1) {
        // Rules span the terminal, but piped output (where the terminal is 10 000 columns wide) gets a fixed width
        val width = if (terminal.terminalInfo.outputInteractive) terminal.size.width else PIPED_RULE_WIDTH
        val rule = HorizontalRule(
            title = Text(TextStyles.bold(text.uppercase())),
            ruleCharacter = if (level == 1) "━" else "─",
            ruleStyle = gray,
            titleAlign = TextAlign.LEFT
        )

        terminal.println("")
        terminal.println(rule.render(terminal, width))
    }

    fun debug(message: String) {
        println(message)
    }

    private companion object {
        const val NON_INTERACTIVE_WIDTH = 10_000
        const val PIPED_RULE_WIDTH = 80
    }
}
