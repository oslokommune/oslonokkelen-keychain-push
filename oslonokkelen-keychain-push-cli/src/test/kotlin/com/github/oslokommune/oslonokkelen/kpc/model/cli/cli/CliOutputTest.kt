package com.github.oslokommune.oslonokkelen.kpc.model.cli.cli

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.io.ByteArrayOutputStream
import java.io.PrintStream

internal class CliOutputTest {

    @Test
    fun `Every column of a table that fits is as wide as its widest value`() {
        val printed = captureStdout {
            CliOutput().table {
                headers("Phone number", "Status", "Code", "Guests", "Invited at", "Joined at", "Name")
                row("+47 99999901", "joined", "F1DW5Z", "May invite", "2026-11-30T22:55:31Z", "2026-11-30T22:55:37Z", "Hetro Tim")
                row("+47 99999902", "invited", "X2BWFH", "-", "2026-11-30T22:55:31Z", "-", "-")
            }
        }

        assertThat(printed.lines().map { line -> line.trimEnd() }).containsSubsequence(
            " Phone number │ Status  │ Code   │ Guests     │ Invited at           │ Joined at            │ Name",
            " +47 99999901 │ joined  │ F1DW5Z │ May invite │ 2026-11-30T22:55:31Z │ 2026-11-30T22:55:37Z │ Hetro Tim",
            " +47 99999902 │ invited │ X2BWFH │ -          │ 2026-11-30T22:55:31Z │ -                    │ -"
        )
    }

    private fun captureStdout(block: () -> Unit): String {
        val original = System.out
        val buffer = ByteArrayOutputStream()
        System.setOut(PrintStream(buffer, true, Charsets.UTF_8))
        try {
            block()
        } finally {
            System.setOut(original)
        }
        return buffer.toString(Charsets.UTF_8)
    }
}
