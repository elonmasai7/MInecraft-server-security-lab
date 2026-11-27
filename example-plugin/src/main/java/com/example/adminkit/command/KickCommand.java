package com.example.adminkit.command;

import com.example.adminkit.audit.AuditLogger;
import com.example.adminkit.security.RateLimiter;
import com.example.adminkit.service.ModerationService;
import org.bukkit.command.CommandSender;

import java.util.Arrays;

public final class KickCommand extends SecuredCommand {

    private final ModerationService moderationService;

    public KickCommand(AuditLogger auditLogger, RateLimiter rateLimiter, ModerationService moderationService) {
        super("adminkit.kick", "KICK", auditLogger, rateLimiter);
        this.moderationService = moderationService;
    }

    @Override
    protected CommandOutcome execute(CommandSender sender, String[] args) {
        if (args.length < 2) {
            return CommandOutcome.noop("-", "usage", "Usage: /akkick <player> <reason>");
        }

        String targetName = args[0];
        String rawReason = String.join(" ", Arrays.copyOfRange(args, 1, args.length));
        ModerationService.KickResult result = moderationService.kick(targetName, rawReason);

        return switch (result.type()) {
            case INVALID_USERNAME -> CommandOutcome.deniedValidation(targetName, "malformed target username",
                    "Invalid player name format.");
            case INVALID_REASON -> CommandOutcome.deniedValidation(targetName,
                    "malformed kick reason", "Invalid kick reason (empty, too long, or contains disallowed characters).");
            case TARGET_OFFLINE -> CommandOutcome.deniedValidation(targetName, "target not online",
                    "Player not found or not online.");
            case SUCCESS -> CommandOutcome.allowed(result.target().getName(), "reason=" + result.reason(),
                    "Kicked " + result.target().getName() + ".");
        };
    }
}
