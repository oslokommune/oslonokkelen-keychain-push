package com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.report

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.nio.file.Files
import java.nio.file.Paths

internal class SampleReportTest {

    /**
     * Open `build/sample-report/keychain-report-sample.html` after running this to see the report without a backend
     * to read from.
     */
    @Test
    fun `The sample report renders, and is written to the build folder to look at`() {
        val html = HtmlReport.render(SampleReport.report)

        val path = Paths.get("build", "sample-report", "keychain-report-sample.html")
        Files.createDirectories(path.parent)
        Files.writeString(path, html, Charsets.UTF_8)

        for (listReport in SampleReport.report.lists) {
            assertThat(html).contains("data-list=\"${listReport.list.id}\"")
        }
    }
}
