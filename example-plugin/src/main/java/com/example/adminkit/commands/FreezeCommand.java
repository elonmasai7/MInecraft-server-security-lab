package com.example.adminkit.commands;

import com.example.adminkit.audit.AuditLogger;
import com.example.adminkit.security.InputValidator;
import com.example.adminkit.security.RateLimiter;
import com.example.adminkit.state.FrozenPlayers;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * /akfreeze <player>
 * ----------------------------------------------------------------------
 * Toggles a "frozen" state on a player (actual movement/interaction
 * blocking is enforced by FreezeListener, not this command — this class
 * is purely the permission-checked, validated, audited entry point that
 * flips the flag).
 *
 * This command is a useful teaching complement to Grant/Kick/Ban because
 * it's a *toggle* rather than a one-shot action: it shows the same
 * control pattern applied to state that can be turned on and back off,
 * including making sure both directions (freeze AND unfreeze) are
 * independently audit-logged — a surprisingly common real-world gap is
 * logging the "punish" action but not the "undo" action, which leaves
 * an incomplete picture during an investigation.
 */
public final class FreezeCommand implements CommandExecutor {

    private final AuditLogger auditLogger;
    private final RateLimiter rateLimiter;
    private final FrozenPlayers frozenPlayers;

    public FreezeCommand(AuditLogger auditLogger, RateLimiter rateLimiter, FrozenPlayers frozenPlayers) {
        this.auditLogger = auditLogger;
        this.rateLimiter = rateLimiter;
        this.frozenPlayers = frozenPlayers;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("adminkit.freeze")) {
            sender.sendMessage(ChatColor.RED + "You do not have permission to do that.");
            auditLogger.logAction(sender.getName(), "FREEZE", "-", "DENIED_PERMISSION",
                    "sender lacked adminkit.freeze");
            return true;
        }

        if (!rateLimiter.tryAcquire(sender.getName())) {
            sender.sendMessage(ChatColor.RED + "Rate limit exceeded. Try again shortly.");
            auditLogger.logAction(sender.getName(), "FREEZE", "-", "DENIED_RATE_LIMIT",
                    "actor exceeded action budget");
            return true;
        }

        if (args.length != 1) {
            sender.sendMessage(ChatColor.YELLOW + "Usage: /akfreeze <player>");
            return true;
        }

        String targetName = args[0];
        if (!InputValidator.isValidUsername(targetName)) {
            sender.sendMessage(ChatColor.RED + "Invalid player name format.");
            auditLogger.logAction(sender.getName(), "FREEZE", targetName, "DENIED_VALIDATION",
                    "malformed target username");
            return true;
        }

        Player target = Bukkit.getPlayerExact(targetName);
        if (target == null || !target.isOnline()) {
            sender.sendMessage(ChatColor.RED + "Player not found or not online.");
            auditLogger.logAction(sender.getName(), "FREEZE", targetName, "DENIED_VALIDATION",
                    "target not online");
            return true;
        }

        boolean wasFrozen = frozenPlayers.isFrozen(target.getUniqueId());
        if (wasFrozen) {
            frozenPlayers.unfreeze(target.getUniqueId());
            sender.sendMessage(ChatColor.GREEN + "Unfroze " + target.getName() + ".");
            target.sendMessage(ChatColor.GREEN + "You have been unfrozen.");
            auditLogger.logAction(sender.getName(), "UNFREEZE", target.getName(), "ALLOWED", "-");
        } else {
            frozenPlayers.freeze(target.getUniqueId());
            sender.sendMessage(ChatColor.GREEN + "Froze " + target.getName() + ".");
            target.sendMessage(ChatColor.RED + "You have been frozen by staff. Do not log out.");
            auditLogger.logAction(sender.getName(), "FREEZE", target.getName(), "ALLOWED", "-");
        }

        return true;
    }
}
