package com.github.oslokommune.oslonokkelen.kpc.model.cli.cli

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

internal class CompletionListsTest {

    @TempDir
    private lateinit var tempDir: Path

    @Test
    fun `The lists of a profile are written one id per line to a file named after the profile`() {
        CompletionLists(tempDir).writeLists("origo-booking@https://backend.example.com", listOf("booking-4712", "booking-4711"))

        assertThat(Files.readString(tempDir.resolve("lists/origo-booking_https___backend.example.com.txt"))).isEqualTo("booking-4711\nbooking-4712\n")
    }

    @Test
    fun `A list that is pushed is added, and one that is deleted is removed`() {
        val completionLists = CompletionLists(tempDir)
        completionLists.writeLists("origo-booking@https://backend.example.com", listOf("booking-4711"))

        completionLists.addList("origo-booking@https://backend.example.com", "booking-4712")
        completionLists.removeList("origo-booking@https://backend.example.com", "booking-4711")

        assertThat(completionLists.readLists("origo-booking@https://backend.example.com")).containsExactly("booking-4712")
    }
}
