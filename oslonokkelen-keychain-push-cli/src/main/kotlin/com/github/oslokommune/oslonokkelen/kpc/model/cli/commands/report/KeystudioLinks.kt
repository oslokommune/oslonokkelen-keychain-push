package com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.report

import com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.config.AddProfileCommand
import java.net.URLEncoder

/**
 * Where the things in a report are in Keystudio, the admin application. The paths are the ones Keystudio's router has
 * and backend's `ExternalUriGenerator` makes links with.
 *
 * Push API v3 says what an asset opens by name only, so there is nothing to make a link to a door from.
 *
 * @param baseUri Where Keystudio is, like [PROD].
 */
internal class KeystudioLinks(baseUri: String) {

    private val baseUri = baseUri.trimEnd('/')

    /**
     * The third party system, with its asset mapping. In Keystudio's control panel, so for super admins.
     */
    fun system(systemId: String): String {
        return "$baseUri/kontrollpanel/tredjepart/${segment(systemId)}"
    }

    /**
     * A list, which Keystudio has under "Tilgangslister" as a booking.
     */
    fun list(systemId: String, listId: String): String {
        return "$baseUri/tilgangslister/booking/${segment(systemId)}_${segment(listId)}"
    }

    /**
     * Everyone with a key from the list, members and guests alike.
     */
    fun listMembers(systemId: String, listId: String): String {
        return "${list(systemId, listId)}/tilgangskontroll"
    }

    fun listAuditLog(systemId: String, listId: String): String {
        return "${list(systemId, listId)}/auditlog"
    }

    private fun segment(id: String): String {
        return URLEncoder.encode(id, Charsets.UTF_8)
    }

    companion object {

        /** admin.oslonøkkelen.no */
        const val PROD = "https://admin.xn--oslonkkelen-kgb.no"

        /**
         * Keystudio for the environment a backend is in, when that can be told from where the backend is.
         */
        fun forBackend(backendUri: String): String? {
            return PROD.takeIf { backendUri.trimEnd('/') == AddProfileCommand.DEFAULT_BACKEND_URI }
        }
    }
}
