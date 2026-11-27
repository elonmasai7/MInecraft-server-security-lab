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
 * /akgrant <player> <role>
 * ----------------------------------------------------------------------
 * This command is the central "account takeover" teaching example.
 *
 * WHY THIS COMMAND MATTERS FOR SECURITY TRAINING:
 * A command like this — one that changes another player's privilege
 * level — is exactly the kind of command that, if written carelessly,
 * becomes an account-takeover / privilege-escalation primitive:
 *
 *   - If the permission check is missing or checked incorrectly
 *     (e.g. checking `sender.isOp()` instead of a dedicated permission
 *     node, or checking it in the wrong order relative to the action),
 *     any player could grant themselves or an accomplice elevated
 *     in-game privileges.
 *   - If the "role" argument isn't validated against a fixed allowlist,
 *     an attacker might be able to supply a crafted string that gets
 *     used to build a permission-node string, a file path, or a
 *     reflective call elsewhere in a larger, less careful plugin —
 *     turning a simple role-grant feature into an injection point.
 *   - If the action isn't audit-logged, a successful unauthorized grant
 *     is invisible until the attacker has already used the elevated
 *     access for something worse.
 *
 * This implementation closes all three gaps deliberately and visibly,
 * so it can be read side-by-side with docs/01's hardening checklist.
 */
public final class GrantCommand implements CommandExecutor {

    private final AuditLogger auditLogger;
    private final RateLimiter rateLimiter;

    public GrantCommand(AuditLogger auditLogger, RateLimiter rateLimiter) {
        this.auditLogger = auditLogger;
        this.rateLimiter = rateLimiter;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        // --- Control 1: explicit permission check, done here, not just
        // relied upon from plugin.yml's `permission:` field. Bukkit will
        // already block senders without the permission from reaching this
        // method when `permission:` is set in plugin.yml, but we check
        // again defensively: plugin.yml enforcement can be bypassed by
        // other plugins calling this executor directly, and defense in
        // depth means never trusting a single enforcement point.
        if (!sender.hasPermission("adminkit.grant")) {
            sender.sendMessage(ChatColor.RED + "You do not have permission to do that.");
            auditLogger.logAction(senderName(sender), "GRANT", "-", "DENIED_PERMISSION",
                    "sender lacked adminkit.grant");
            return true;
        }

        // --- Control 2: rate limiting, applied after permission check so
        // we don't burn rate-limit budget validating unauthorized senders.
        if (!rateLimiter.tryAcquire(senderName(sender))) {
            sender.sendMessage(ChatColor.RED + "Rate limit exceeded. Try again shortly.");
            auditLogger.logAction(senderName(sender), "GRANT", "-", "DENIED_RATE_LIMIT",
                    "actor exceeded action budget");
            return true;
        }

        if (args.length != 2) {
            sender.sendMessage(ChatColor.YELLOW + "Usage: /akgrant <player> <role>");
            sender.sendMessage(ChatColor.YELLOW + "Allowed roles: " + String.join(", ", InputValidator.allowedRoles()));
            return true;
        }

        String targetName = args[0];
        String role = args[1].toLowerCase();

        // --- Control 3: strict allowlist validation of BOTH arguments.
        // We validate before touching Bukkit's player lookup or doing
        // anything with the role string, and we fail closed (reject and
        // log) rather than attempting to "clean up" malformed input.
        if (!InputValidator.isValidUsername(targetName)) {
            sender.sendMessage(ChatColor.RED + "Invalid player name format.");
            auditLogger.logAction(senderName(sender), "GRANT", targetName, "DENIED_VALIDATION",
                    "malformed target username");
            return true;
        }

        if (!InputValidator.isValidRole(role)) {
            sender.sendMessage(ChatColor.RED + "Invalid role. Allowed roles: "
                    + String.join(", ", InputValidator.allowedRoles()));
            auditLogger.logAction(senderName(sender), "GRANT", targetName, "DENIED_VALIDATION",
                    "role not in allowlist: " + role);
            return true;
        }

        Player target = Bukkit.getPlayerExact(targetName);
        if (target == null || !target.isOnline()) {
            sender.sendMessage(ChatColor.RED + "Player not found or not online.");
            auditLogger.logAction(senderName(sender), "GRANT", targetName, "DENIED_VALIDATION",
                    "target not online");
            return true;
        }

        // The actual effect: a real deployment would plug into your
        // permissions plugin's API here (LuckPerms, etc.) using the
        // already-validated role string as a key into your OWN mapping
        // table — never used to construct a dynamic node string directly
        // from user input.
        applyRole(target, role);

        sender.sendMessage(ChatColor.GREEN + "Granted role '" + role + "' to " + target.getName());
        target.sendMessage(ChatColor.GREEN + "You have been granted the '" + role + "' role by "
                + senderName(sender) + ".");

        auditLogger.logAction(senderName(sender), "GRANT", target.getName(), "ALLOWED",
                "role=" + role);
        return true;
    }

    /**
     * Placeholder for integration with a real permissions backend.
     * Deliberately not implemented with a fake/toy permission system here
     * because that would invite copy-pasting an insecure stand-in into
     * production; wire this to LuckPerms or your server's permissions API.
     */
    private void applyRole(Player target, String role) {
        target.sendMessage(ChatColor.GRAY + "[AdminKit] (demo) role-application hook called for: " + role);
    }

    private String senderName(CommandSender sender) {
        return sender.getName();
    }
}
