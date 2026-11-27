package com.example.adminkit.command;

import com.example.adminkit.audit.AuditLogger;
import com.example.adminkit.security.RateLimiter;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;

public abstract class SecuredCommand implements CommandExecutor {

    private final String permission;
    private final String actionTag;
    private final AuditLogger auditLogger;
    private final RateLimiter rateLimiter;

    protected SecuredCommand(String permission, String actionTag, AuditLogger auditLogger, RateLimiter rateLimiter) {
        this.permission = permission;
        this.actionTag = actionTag;
        this.auditLogger = auditLogger;
        this.rateLimiter = rateLimiter;
    }

    @Override
    public final boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission(permission)) {
            sender.sendMessage(ChatColor.RED + "You do not have permission to do that.");
            auditLogger.logAction(sender.getName(), actionTag, "-", "DENIED_PERMISSION", "missing " + permission);
            return true;
        }

        if (requiresRateLimit() && !rateLimiter.tryAcquire(sender.getName())) {
            sender.sendMessage(ChatColor.RED + "Rate limit exceeded. Try again shortly.");
            auditLogger.logAction(sender.getName(), actionTag, "-", "DENIED_RATE_LIMIT", "actor exceeded action budget");
            return true;
        }

        CommandOutcome outcome = execute(sender, args);

        String resolvedAction = outcome.actionOverride() != null ? outcome.actionOverride() : actionTag;
        auditLogger.logAction(sender.getName(), resolvedAction, outcome.target(), outcome.status().name(), outcome.detail());

        ChatColor color = outcome.status() == CommandOutcome.Status.ALLOWED ? ChatColor.GREEN
                : outcome.status() == CommandOutcome.Status.NOOP ? ChatColor.YELLOW
                : ChatColor.RED;

        for (String message : outcome.senderMessages()) {
            sender.sendMessage(color + message);
        }

        return true;
    }

    protected boolean requiresRateLimit() {
        return true;
    }

    protected abstract CommandOutcome execute(CommandSender sender, String[] args);
}
