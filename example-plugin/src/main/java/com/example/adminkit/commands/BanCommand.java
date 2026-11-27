package com.example.adminkit.commands;

import com.example.adminkit.audit.AuditLogger;
import com.example.adminkit.security.InputValidator;
import com.example.adminkit.security.RateLimiter;
import com.example.adminkit.state.BanList;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Map;

/**
 * /akban <add|remove|list> ...
 * ----------------------------------------------------------------------
 * A ban-list manager, structured as a single subcommand dispatcher so
 * the three ban-list operations share one permission node and one audit
 * trail "action family" (BAN_ADD / BAN_REMOVE / BAN_LIST), which is a
 * pattern you'll see in most real admin plugins (one broad permission
 * for a related group of actions, with the specific action recorded in
 * the audit detail rather than as a separate permission per verb).
 *
 * Subcommands:
 *   /akban add <player> <reason>     persist a ban entry
 *   /akban remove <player>           remove a ban entry
 *   /akban list                      show current ban entries
 *
 * Every subcommand still goes through the same three controls as every
 * other AdminKit command: permission check -> rate limit -> validation
 * -> action -> audit log. Nothing here is special-cased.
 */
public final class BanCommand implements CommandExecutor {

    private final AuditLogger auditLogger;
    private final RateLimiter rateLimiter;
    private final BanList banList;

    public BanCommand(AuditLogger auditLogger, RateLimiter rateLimiter, BanList banList) {
        this.auditLogger = auditLogger;
        this.rateLimiter = rateLimiter;
        this.banList = banList;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("adminkit.ban")) {
            sender.sendMessage(ChatColor.RED + "You do not have permission to do that.");
            auditLogger.logAction(sender.getName(), "BAN", "-", "DENIED_PERMISSION",
                    "sender lacked adminkit.ban");
            return true;
        }

        if (args.length < 1) {
            sendUsage(sender);
            return true;
        }

        String sub = args[0].toLowerCase();
        String[] rest = java.util.Arrays.copyOfRange(args, 1, args.length);

        return switch (sub) {
            case "add" -> handleAdd(sender, rest);
            case "remove" -> handleRemove(sender, rest);
            case "list" -> handleList(sender);
            default -> {
                sendUsage(sender);
                yield true;
            }
        };
    }

    private boolean handleAdd(CommandSender sender, String[] args) {
        if (!rateLimiter.tryAcquire(sender.getName())) {
            sender.sendMessage(ChatColor.RED + "Rate limit exceeded. Try again shortly.");
            auditLogger.logAction(sender.getName(), "BAN_ADD", "-", "DENIED_RATE_LIMIT",
                    "actor exceeded action budget");
            return true;
        }

        if (args.length < 2) {
            sender.sendMessage(ChatColor.YELLOW + "Usage: /akban add <player> <reason>");
            return true;
        }

        String targetName = args[0];
        String rawReason = String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length));

        if (!InputValidator.isValidUsername(targetName)) {
            sender.sendMessage(ChatColor.RED + "Invalid player name format.");
            auditLogger.logAction(sender.getName(), "BAN_ADD", targetName, "DENIED_VALIDATION",
                    "malformed target username");
            return true;
        }

        String reason = InputValidator.validateBanReason(rawReason);
        if (reason == null) {
            sender.sendMessage(ChatColor.RED + "Invalid ban reason (empty, too long, or contains disallowed characters).");
            auditLogger.logAction(sender.getName(), "BAN_ADD", targetName, "DENIED_VALIDATION",
                    "malformed ban reason");
            return true;
        }

        banList.addBan(targetName, reason);

        // If the target happens to be online right now, remove them
        // immediately rather than waiting for their next join attempt.
        Player online = Bukkit.getPlayerExact(targetName);
        if (online != null && online.isOnline()) {
            online.kickPlayer(ChatColor.RED + "You have been banned: " + reason);
        }

        sender.sendMessage(ChatColor.GREEN + "Banned " + targetName + ": " + reason);
        auditLogger.logAction(sender.getName(), "BAN_ADD", targetName, "ALLOWED", "reason=" + reason);
        return true;
    }

    private boolean handleRemove(CommandSender sender, String[] args) {
        if (!rateLimiter.tryAcquire(sender.getName())) {
            sender.sendMessage(ChatColor.RED + "Rate limit exceeded. Try again shortly.");
            auditLogger.logAction(sender.getName(), "BAN_REMOVE", "-", "DENIED_RATE_LIMIT",
                    "actor exceeded action budget");
            return true;
        }

        if (args.length < 1) {
            sender.sendMessage(ChatColor.YELLOW + "Usage: /akban remove <player>");
            return true;
        }

        String targetName = args[0];
        if (!InputValidator.isValidUsername(targetName)) {
            sender.sendMessage(ChatColor.RED + "Invalid player name format.");
            auditLogger.logAction(sender.getName(), "BAN_REMOVE", targetName, "DENIED_VALIDATION",
                    "malformed target username");
            return true;
        }

        boolean removed = banList.removeBan(targetName);
        if (removed) {
            sender.sendMessage(ChatColor.GREEN + "Removed ban for " + targetName + ".");
            auditLogger.logAction(sender.getName(), "BAN_REMOVE", targetName, "ALLOWED", "-");
        } else {
            sender.sendMessage(ChatColor.YELLOW + targetName + " was not banned.");
            auditLogger.logAction(sender.getName(), "BAN_REMOVE", targetName, "ALLOWED", "no-op: not banned");
        }
        return true;
    }

    private boolean handleList(CommandSender sender) {
        Map<String, BanList.Entry> entries = banList.all();
        sender.sendMessage(ChatColor.GOLD + "--- AdminKit ban list (" + entries.size() + ") ---");
        for (BanList.Entry entry : entries.values()) {
            sender.sendMessage(ChatColor.GRAY + entry.username() + " | " + entry.bannedAt()
                    + " | " + entry.reason());
        }
        auditLogger.logAction(sender.getName(), "BAN_LIST", "-", "ALLOWED", "count=" + entries.size());
        return true;
    }

    private void sendUsage(CommandSender sender) {
        sender.sendMessage(ChatColor.YELLOW + "Usage: /akban <add|remove|list> ...");
    }
}
