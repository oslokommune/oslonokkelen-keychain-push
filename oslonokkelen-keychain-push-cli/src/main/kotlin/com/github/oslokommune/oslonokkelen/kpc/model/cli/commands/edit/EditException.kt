package com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.edit

/**
 * Input the editor can't use. The menu shows the message and asks again, so it doesn't end the command.
 */
class EditException(message: String) : Exception(message)
