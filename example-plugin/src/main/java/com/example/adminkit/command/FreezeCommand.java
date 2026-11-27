package com.example.adminkit.command;

import com.example.adminkit.audit.AuditLogger;
import com.example.adminkit.security.RateLimiter;
import com.example.adminkit.service.ModerationService;
import org.bukkit.command.CommandSender;

public final class FreezeCommand extends SecuredCommand {

    private final ModerationService moderationService;

    public FreezeCommand(AuditLogger auditLogger, RateLimiter rateLimiter, ModerationService moderationService) {
        super("adminkit.freeze", "FREEZE", auditLogger, rateLimiter);
        this.moderationService = moderationService;
    }

    @Override
    protected CommandOutcome execute(CommandSender sender, String[] args) {
        if (args.length != 1) {
            return CommandOutcome.noop("-", "usage", "Usage: /akfreeze <player>");
        }

        String targetName = args[0];
        ModerationService.FreezeResult result = moderationService.toggleFreeze(targetName);

        return switch (result.type()) {
            case INVALID_USERNAME -> CommandOutcome.deniedValidation(targetName, "malformed target username",
                    "Invalid player name format.");
            case TARGET_OFFLINE -> CommandOutcome.deniedValidation(targetName, "target not online",
                    "Player not found or not online.");
            case FROZEN -> {
                result.target().sendMessage("You have been frozen by staff. Do not log out.");
                yield CommandOutcome.allowed(result.target().getName(), "-", "Froze " + result.target().getName() + ".");
            }
            case UNFROZEN -> {
                result.target().sendMessage("You have been unfrozen.");
                yield CommandOutcome.allowed(result.target().getName(), "-", "Unfroze " + result.target().getName() + ".")
                        .withAction("UNFREEZE");
            }
        };
    }
}
