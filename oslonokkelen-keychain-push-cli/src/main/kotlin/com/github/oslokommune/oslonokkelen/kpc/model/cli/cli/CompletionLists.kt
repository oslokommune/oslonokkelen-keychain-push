package com.github.oslokommune.oslonokkelen.kpc.model.cli.cli

import com.github.ajalt.clikt.completion.CompletionCandidates
import java.nio.file.Files
import java.nio.file.Path
import kotlin.text.Charsets.UTF_8

/**
 * Plain-text lists of ids for tab completion, one id per line. Completion only reads these files, so pressing tab
 * never starts a JVM or calls backend, and an id completes once a command has seen it.
 *
 * @property folder `~/.config/oslonokkelen/keychain-pusher-completion` outside tests.
 */
class CompletionLists(private val folder: Path) {

    fun writeProfiles(profileIds: Collection<String>) {
        write(folder.resolve(PROFILES_FILE), profileIds)
    }

    /**
     * Replaces the list ids known for [profileId], as `lists` sees them.
     */
    fun writeLists(profileId: String, listIds: Collection<String>) {
        write(listsFile(profileId), listIds)
    }

    fun addList(profileId: String, listId: String) {
        write(listsFile(profileId), readLists(profileId) + listId)
    }

    fun removeList(profileId: String, listId: String) {
        write(listsFile(profileId), readLists(profileId) - listId)
    }

    fun readLists(profileId: String): Set<String> {
        val file = listsFile(profileId)
        return if (Files.exists(file)) Files.readAllLines(file, UTF_8).filter { line -> line.isNotBlank() }.toSet() else emptySet()
    }

    private fun listsFile(profileId: String): Path {
        // A profile id is `system@https://host`, which can't be a file name as it is
        return folder.resolve(LISTS_FOLDER).resolve(profileId.replace(Regex("[^A-Za-z0-9._-]"), "_") + ".txt")
    }

    private fun write(file: Path, ids: Collection<String>) {
        Files.createDirectories(file.parent)
        Files.writeString(file, ids.toSortedSet().joinToString("") { id -> "$id\n" }, UTF_8)
    }

    companion object {

        const val FOLDER_NAME = "keychain-pusher-completion"
        private const val PROFILES_FILE = "profiles.txt"
        private const val LISTS_FOLDER = "lists"
        private const val SHELL_FOLDER = "\"\$HOME\"/.config/oslonokkelen/$FOLDER_NAME"

        /**
         * The profile ids, as the config file has them.
         */
        val profileIds: CompletionCandidates = CompletionCandidates.Custom.fromStdout("cat $SHELL_FOLDER/$PROFILES_FILE 2>/dev/null")

        /**
         * List ids seen with any profile.
         */
        val listIds: CompletionCandidates = CompletionCandidates.Custom.fromStdout("cat $SHELL_FOLDER/$LISTS_FOLDER/*.txt 2>/dev/null | sort -u")
    }
}
