package com.example.adminkit.commands;

import com.example.adminkit.audit.AuditLogger;
import com.example.adminkit.security.InputValidator;
import com.example.adminkit.security.RateLimiter;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * /akkick <player> <reason...>
 * ----------------------------------------------------------------------
 * Same control pattern as GrantCommand (permission check, rate limit,
 * input validation, audit log), applied to a destructive-but-reversible
 * action. Included to show the pattern is reusable across commands
 * rather than being special-cased for one feature.
 */
public final class KickCommand implements CommandExecutor {

    private final AuditLogger auditLogger;
    private final RateLimiter rateLimiter;

    public KickCommand(AuditLogger auditLogger, RateLimiter rateLimiter) {
        this.auditLogger = auditLogger;
        this.rateLimiter = rateLimiter;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("adminkit.kick")) {
            sender.sendMessage(ChatColor.RED + "You do not have permission to do that.");
            auditLogger.logAction(sender.getName(), "KICK", "-", "DENIED_PERMISSION",
                    "sender lacked adminkit.kick");
            return true;
        }

        if (!rateLimiter.tryAcquire(sender.getName())) {
            sender.sendMessage(ChatColor.RED + "Rate limit exceeded. Try again shortly.");
            auditLogger.logAction(sender.getName(), "KICK", "-", "DENIED_RATE_LIMIT",
                    "actor exceeded action budget");
            return true;
        }

        if (args.length < 2) {
            sender.sendMessage(ChatColor.YELLOW + "Usage: /akkick <player> <reason>");
            return true;
        }

        String targetName = args[0];
        String rawReason = String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length));

        if (!InputValidator.isValidUsername(targetName)) {
            sender.sendMessage(ChatColor.RED + "Invalid player name format.");
            auditLogger.logAction(sender.getName(), "KICK", targetName, "DENIED_VALIDATION",
                    "malformed target username");
            return true;
        }

        String reason = InputValidator.validateKickReason(rawReason);
        if (reason == null) {
            sender.sendMessage(ChatColor.RED + "Invalid kick reason (empty, too long, or contains disallowed characters).");
            auditLogger.logAction(sender.getName(), "KICK", targetName, "DENIED_VALIDATION",
                    "malformed kick reason");
            return true;
        }

        Player target = Bukkit.getPlayerExact(targetName);
        if (target == null || !target.isOnline()) {
            sender.sendMessage(ChatColor.RED + "Player not found or not online.");
            auditLogger.logAction(sender.getName(), "KICK", targetName, "DENIED_VALIDATION",
                    "target not online");
            return true;
        }

        target.kickPlayer(ChatColor.RED + "Kicked by " + sender.getName() + ": " + reason);
        sender.sendMessage(ChatColor.GREEN + "Kicked " + target.getName() + ".");

        auditLogger.logAction(sender.getName(), "KICK", target.getName(), "ALLOWED", "reason=" + reason);
        return true;
    }
}
