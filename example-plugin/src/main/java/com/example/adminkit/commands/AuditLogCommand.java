package com.example.adminkit.commands;

import com.example.adminkit.audit.AuditLogger;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;

import java.util.List;

/**
 * /akauditlog [count]
 * ----------------------------------------------------------------------
 * Read-only viewer for the audit trail. Gated behind its own permission
 * node (adminkit.audit.view) separate from grant/kick, since "who can
 * perform privileged actions" and "who can review the record of
 * privileged actions" are different trust decisions — a server might
 * want auditors who can review logs but not grant/kick themselves.
 *
 * The count argument is validated as a bounded integer so it can't be
 * used to request an absurd amount of data or passed through as a raw
 * string anywhere.
 */
public final class AuditLogCommand implements CommandExecutor {

    private static final int DEFAULT_COUNT = 10;
    private static final int MAX_COUNT = 100;

    private final AuditLogger auditLogger;

    public AuditLogCommand(AuditLogger auditLogger) {
        this.auditLogger = auditLogger;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("adminkit.audit.view")) {
            sender.sendMessage(ChatColor.RED + "You do not have permission to do that.");
            auditLogger.logAction(sender.getName(), "AUDIT_VIEW", "-", "DENIED_PERMISSION",
                    "sender lacked adminkit.audit.view");
            return true;
        }

        int count = DEFAULT_COUNT;
        if (args.length >= 1) {
            try {
                count = Integer.parseInt(args[0]);
            } catch (NumberFormatException e) {
                sender.sendMessage(ChatColor.RED + "Count must be a number.");
                return true;
            }
            if (count < 1 || count > MAX_COUNT) {
                sender.sendMessage(ChatColor.RED + "Count must be between 1 and " + MAX_COUNT + ".");
                return true;
            }
        }

        List<String> lines = auditLogger.tail(count);
        sender.sendMessage(ChatColor.GOLD + "--- AdminKit audit log (last " + lines.size() + ") ---");
        for (String line : lines) {
            sender.sendMessage(ChatColor.GRAY + line);
        }

        auditLogger.logAction(sender.getName(), "AUDIT_VIEW", "-", "ALLOWED", "count=" + count);
        return true;
    }
}
