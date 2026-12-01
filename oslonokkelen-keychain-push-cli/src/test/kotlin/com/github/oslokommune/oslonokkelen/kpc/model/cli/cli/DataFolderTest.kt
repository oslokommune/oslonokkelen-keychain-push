package com.github.oslokommune.oslonokkelen.kpc.model.cli.cli

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.nio.file.Paths

internal class DataFolderTest {

    @Test
    fun `A bare name is a yaml file in the data folder`() {
        assertThat(DataFolder.listFile("booking-4711")).isEqualTo(Paths.get("data/booking-4711.yaml"))
        assertThat(DataFolder.listFile("booking-4711.yaml")).isEqualTo(Paths.get("data/booking-4711.yaml"))
        assertThat(DataFolder.listFile("booking-4711.yml")).isEqualTo(Paths.get("data/booking-4711.yml"))
    }

    @Test
    fun `A path with a folder is used as it is`() {
        assertThat(DataFolder.listFile("./booking-4711.yaml")).isEqualTo(Paths.get("./booking-4711.yaml"))
        assertThat(DataFolder.listFile("data/booking-4711.yaml")).isEqualTo(Paths.get("data/booking-4711.yaml"))
        assertThat(DataFolder.listFile("/tmp/booking-4711")).isEqualTo(Paths.get("/tmp/booking-4711"))
    }
}
