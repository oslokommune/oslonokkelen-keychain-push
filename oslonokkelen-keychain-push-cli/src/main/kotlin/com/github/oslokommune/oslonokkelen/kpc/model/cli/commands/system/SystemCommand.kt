package com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.system

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.core.Context
import com.github.oslokommune.oslonokkelen.kpc.model.cli.cli.CliOutput
import com.github.oslokommune.oslonokkelen.kpc.model.cli.cli.CliService
import com.github.oslokommune.oslonokkelen.kpc.model.cli.cli.apiVersionOption
import com.github.oslokommune.oslonokkelen.kpc.model.cli.config.Configuration

class SystemCommand(
    private val out: CliOutput,
    private val cliService: CliService
) : CliktCommand(
    name = "system"
) {

    private val api by apiVersionOption()

    override fun help(context: Context): String {
        return "Describe your system: its name, the assets rules may use and what each opens, and its limits"
    }

    override fun run() {
        val session = cliService.activeSession(api)
        out.debug("Describing system from ${session.profile.backendUri} with push API ${session.apiVersion.label}")

        when (session.apiVersion) {
            Configuration.ApiVersion.V2 -> session.withV2Client { pushClient ->
                val description = pushClient.describeSystem()

                out.keyValues {
                    add("Name", description.name)
                    add("System id", description.id)
                    add("Information", description.information)
                }

                if (description.assetIds.isNotEmpty()) {
                    out.table(caption = "Assets") {
                        headers("Asset id")
                        for (assetId in description.assetIds) {
                            row(assetId.id)
                        }
                    }
                } else {
                    echo("No assets")
                }
            }

            Configuration.ApiVersion.V3 -> session.withV3Client { pushClient ->
                val description = pushClient.describeSystem()

                out.keyValues {
                    add("Name", description.name)
                    add("System id", description.id)
                    add("Max members per list", description.limits.maxMembersPerList.toString())
                    add("Max rules per list", description.limits.maxRulesPerList.toString())
                    add("Max links per list", description.limits.maxLinksPerList.toString())
                }

                if (description.assets.isNotEmpty()) {
                    out.table(caption = "Assets") {
                        headers("Asset id", "Opens", "Image")
                        for (asset in description.assets) {
                            if (asset.opens.isEmpty()) {
                                row(asset.id, "", "")
                            }
                            for (operation in asset.opens) {
                                row(asset.id, operation.name, operation.imageUri ?: "")
                            }
                        }
                    }
                } else {
                    echo("No assets")
                }
            }
        }
    }
}
