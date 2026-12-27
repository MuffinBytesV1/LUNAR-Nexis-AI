package com.example.data.cloud

sealed interface ParsedAdminCommand {
    data class Ban(val target: String, val reason: String) : ParsedAdminCommand
    data class Unban(val target: String) : ParsedAdminCommand
    data class Kick(val target: String, val reason: String) : ParsedAdminCommand
    data class SetLimited(val target: String, val dailyLimit: Long) : ParsedAdminCommand
    data class SetUnlimited(val target: String) : ParsedAdminCommand
    data class GiveAll(val tier: String, val dailyLimit: Long = DEFAULT_LIMITED_DAILY_QUOTA) : ParsedAdminCommand
    data class ResetUsage(val target: String) : ParsedAdminCommand
    data object Help : ParsedAdminCommand
    data class Invalid(val message: String) : ParsedAdminCommand
}

object AdminCommandParser {
    val quickTemplates = listOf(
        "/help",
        "/giveall unlimited",
        "/giveall limited 15",
        "/resetusage all",
        "/ban ",
        "/unban ",
        "/kick ",
        "/limit ",
        "/unlimited ",
    )

    val helpText: String = """
        Available Admin Commands:
        • /ban <email|@handle|uid> [reason]
        • /unban <email|@handle|uid>
        • /kick <email|@handle|uid> [reason]
        • /limit <email|@handle|uid> <amount>
        • /unlimited <email|@handle|uid>
        • /giveall unlimited
        • /giveall limited <amount>
        • /resetusage <email|@handle|uid|all>
    """.trimIndent()

    fun parse(rawInput: String): ParsedAdminCommand {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return ParsedAdminCommand.Invalid("Enter a command (try /help).")
        val normalized = if (trimmed.startsWith("/")) trimmed.drop(1) else trimmed
        val parts = normalized.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (parts.isEmpty()) return ParsedAdminCommand.Invalid("Enter a command (try /help).")

        val cmd = parts[0].lowercase()
        return when (cmd) {
            "help", "?" -> ParsedAdminCommand.Help
            "ban" -> {
                if (parts.size < 2) ParsedAdminCommand.Invalid("Usage: /ban <email|@handle|uid> [reason]")
                else ParsedAdminCommand.Ban(parts[1], parts.drop(2).joinToString(" "))
            }
            "unban", "pardon" -> {
                if (parts.size < 2) ParsedAdminCommand.Invalid("Usage: /unban <email|@handle|uid>")
                else ParsedAdminCommand.Unban(parts[1])
            }
            "kick" -> {
                if (parts.size < 2) ParsedAdminCommand.Invalid("Usage: /kick <email|@handle|uid> [reason]")
                else ParsedAdminCommand.Kick(parts[1], parts.drop(2).joinToString(" "))
            }
            "limit", "limited" -> {
                if (parts.size < 2) {
                    ParsedAdminCommand.Invalid("Usage: /limit <email|@handle|uid> <daily_amount>")
                } else {
                    val amount = parts.getOrNull(2)?.toLongOrNull() ?: DEFAULT_LIMITED_DAILY_QUOTA
                    if (amount < 1L || amount > 10_000L) {
                        ParsedAdminCommand.Invalid("Daily limit must be between 1 and 10,000.")
                    } else {
                        ParsedAdminCommand.SetLimited(parts[1], amount)
                    }
                }
            }
            "unlimited", "unlimit" -> {
                if (parts.size < 2) ParsedAdminCommand.Invalid("Usage: /unlimited <email|@handle|uid>")
                else ParsedAdminCommand.SetUnlimited(parts[1])
            }
            "giveall" -> {
                val tier = parts.getOrNull(1)?.lowercase()
                when (tier) {
                    "unlimited" -> ParsedAdminCommand.GiveAll("unlimited")
                    "limited" -> {
                        val amount = parts.getOrNull(2)?.toLongOrNull() ?: DEFAULT_LIMITED_DAILY_QUOTA
                        if (amount < 1L || amount > 10_000L) {
                            ParsedAdminCommand.Invalid("Daily limit must be between 1 and 10,000.")
                        } else {
                            ParsedAdminCommand.GiveAll("limited", amount)
                        }
                    }
                    else -> ParsedAdminCommand.Invalid("Usage: /giveall unlimited OR /giveall limited <amount>")
                }
            }
            "resetusage", "reset" -> {
                if (parts.size < 2) ParsedAdminCommand.Invalid("Usage: /resetusage <email|@handle|uid|all>")
                else ParsedAdminCommand.ResetUsage(parts[1])
            }
            else -> ParsedAdminCommand.Invalid("Unknown command '/$cmd'. Type /help to see all commands.")
        }
    }

    fun findUser(users: List<UserAccount>, target: String): UserAccount? {
        val needle = target.trim().lowercase()
        val handleNeedle = if (needle.startsWith("@")) needle else "@$needle"
        return users.firstOrNull { user ->
            user.userId.lowercase() == needle ||
                user.email.lowercase() == needle ||
                user.handle.lowercase() == needle ||
                user.handle.lowercase() == handleNeedle ||
                user.displayName.lowercase() == needle
        }
    }
}
