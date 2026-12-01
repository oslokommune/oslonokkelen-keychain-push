package com.github.oslokommune.oslonokkelen.kpc.model.cli.cli

import java.nio.file.Path
import java.nio.file.Paths

/**
 * `./data`, where `edit` and `report` keep their files unless told otherwise. This repository git-ignores it, since
 * lists and reports hold people's phone numbers.
 */
object DataFolder {

    val path: Path = Paths.get("data")

    fun resolve(fileName: String): Path {
        return path.resolve(fileName)
    }

    /**
     * A bare name is a list file in the data folder, with `.yaml` added when it has no extension: `booking-4711` is
     * `data/booking-4711.yaml`. A path with a folder in it, like `./booking-4711.yaml`, is used as it is.
     */
    fun listFile(name: String): Path {
        val given = Paths.get(name)
        if (given.parent != null) {
            return given
        }
        return resolve(if ('.' in name) name else "$name.yaml")
    }
}
