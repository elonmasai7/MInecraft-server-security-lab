package com.example.adminkit.command;

import com.example.adminkit.audit.AuditLogger;
import com.example.adminkit.security.RateLimiter;
import com.example.adminkit.service.ModerationService;
import com.example.adminkit.state.BanList;
import org.bukkit.command.CommandSender;

import java.util.Arrays;
import java.util.Map;

public final class BanCommand extends SecuredCommand {

    private final ModerationService moderationService;

    public BanCommand(AuditLogger auditLogger, RateLimiter rateLimiter, ModerationService moderationService) {
        super("adminkit.ban", "BAN", auditLogger, rateLimiter);
        this.moderationService = moderationService;
    }

    @Override
    protected CommandOutcome execute(CommandSender sender, String[] args) {
        if (args.length < 1) {
            return CommandOutcome.noop("-", "usage", "Usage: /akban <add|remove|list> ...");
        }

        String sub = args[0].toLowerCase();
        String[] rest = Arrays.copyOfRange(args, 1, args.length);

        return switch (sub) {
            case "add" -> handleAdd(rest);
            case "remove" -> handleRemove(rest);
            case "list" -> handleList();
            default -> CommandOutcome.noop("-", "usage", "Usage: /akban <add|remove|list> ...");
        };
    }

    private CommandOutcome handleAdd(String[] args) {
        if (args.length < 2) {
            return CommandOutcome.noop("-", "usage", "Usage: /akban add <player> <reason>").withAction("BAN_ADD");
        }

        String targetName = args[0];
        String rawReason = String.join(" ", Arrays.copyOfRange(args, 1, args.length));
        ModerationService.BanResult result = moderationService.addBan(targetName, rawReason);

        return switch (result.type()) {
            case INVALID_USERNAME -> CommandOutcome.deniedValidation(targetName, "malformed target username",
                    "Invalid player name format.").withAction("BAN_ADD");
            case INVALID_REASON -> CommandOutcome.deniedValidation(targetName, "malformed ban reason",
                    "Invalid ban reason (empty, too long, or contains disallowed characters).").withAction("BAN_ADD");
            case ADDED -> CommandOutcome.allowed(targetName, "reason=" + result.reason(),
                    "Banned " + targetName + ": " + result.reason()).withAction("BAN_ADD");
            default -> CommandOutcome.noop(targetName, "unexpected", "Unexpected ban state.").withAction("BAN_ADD");
        };
    }

    private CommandOutcome handleRemove(String[] args) {
        if (args.length < 1) {
            return CommandOutcome.noop("-", "usage", "Usage: /akban remove <player>").withAction("BAN_REMOVE");
        }

        String targetName = args[0];
        ModerationService.BanResult result = moderationService.removeBan(targetName);

        return switch (result.type()) {
            case INVALID_USERNAME -> CommandOutcome.deniedValidation(targetName, "malformed target username",
                    "Invalid player name format.").withAction("BAN_REMOVE");
            case REMOVED -> CommandOutcome.allowed(targetName, "-",
                    "Removed ban for " + targetName + ".").withAction("BAN_REMOVE");
            case NOT_BANNED -> CommandOutcome.allowed(targetName, "no-op: not banned",
                    targetName + " was not banned.").withAction("BAN_REMOVE");
            default -> CommandOutcome.noop(targetName, "unexpected", "Unexpected ban state.").withAction("BAN_REMOVE");
        };
    }

    private CommandOutcome handleList() {
        Map<String, BanList.Entry> entries = moderationService.listBans();

        java.util.List<String> lines = new java.util.ArrayList<>();
        lines.add("--- AdminKit ban list (" + entries.size() + ") ---");
        for (BanList.Entry entry : entries.values()) {
            lines.add(entry.username() + " | " + entry.bannedAt() + " | " + entry.reason());
        }

        return new CommandOutcome(CommandOutcome.Status.ALLOWED, "-", "count=" + entries.size(), lines, "BAN_LIST");
    }
}
