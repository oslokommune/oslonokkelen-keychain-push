package com.github.oslokommune.oslonokkelen.kpc.model.cli

import com.github.ajalt.clikt.completion.CompletionCommand
import com.github.ajalt.clikt.core.main
import com.github.ajalt.clikt.core.subcommands
import com.github.oslokommune.oslonokkelen.kpc.model.cli.cli.CliOutput
import com.github.oslokommune.oslonokkelen.kpc.model.cli.cli.CliService
import com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.KeychainCliCommand
import com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.config.AddLegacyProfileCommand
import com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.config.AddProfileCommand
import com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.config.ConfigCommand
import com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.config.CurrentProfileCommand
import com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.config.ListProfilesCommand
import com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.config.RemoveProfileCommand
import com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.config.UseProfileCommand
import com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.delete.DeleteCommand
import com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.edit.EditCommand
import com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.events.EventsCommand
import com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.lists.ListsCommand
import com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.push.PushCommand
import com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.report.ReportCommand
import com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.show.ShowCommand
import com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.system.SystemCommand
import com.github.oslokommune.oslonokkelen.kpc.model.cli.config.ConfigProvider
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO

fun main(args: Array<String>) {
    val out = CliOutput()
    val httpClient = HttpClient(CIO)
    val configurationHandle = ConfigProvider.readConfig(out)
    val service = CliService(configurationHandle, httpClient)

    KeychainCliCommand()
        .subcommands(
            ConfigCommand().subcommands(
                AddProfileCommand(configurationHandle),
                AddLegacyProfileCommand(configurationHandle),
                ListProfilesCommand(out, configurationHandle),
                RemoveProfileCommand(configurationHandle),
                CurrentProfileCommand(configurationHandle),
                UseProfileCommand(configurationHandle)
            ),
            SystemCommand(out, service),
            ListsCommand(out, service),
            ShowCommand(out, service),
            EventsCommand(out, service),
            PushCommand(out, service),
            EditCommand(out, service),
            DeleteCommand(service),
            ReportCommand(out, service),
            CompletionCommand(name = "completion")
        )
        .main(args)
}
