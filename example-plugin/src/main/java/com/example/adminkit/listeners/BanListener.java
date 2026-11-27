package com.example.adminkit.listeners;

import com.example.adminkit.audit.AuditLogger;
import com.example.adminkit.state.BanList;
import org.bukkit.ChatColor;
import org.bukkit.event.EventHandler;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.Listener;

/**
 * BanListener
 * ----------------------------------------------------------------------
 * Enforces AdminKit's ban list at the earliest possible point in the
 * connection sequence: AsyncPlayerPreLoginEvent fires before the player
 * object even exists server-side, which matters for two reasons:
 *
 *   1. Correctness: we want to reject banned players before they
 *      consume a player slot or trigger join-event side effects in
 *      other plugins.
 *   2. Security: checking identity as early as possible, against a
 *      server-side record (the ban list), rather than trusting anything
 *      client-supplied beyond the login name itself, keeps the trust
 *      boundary in the right place.
 *
 * Every denied login attempt by a banned player is itself audit-logged
 * — not just the original ban action — so staff can see *when* a banned
 * account tried to come back, which is often the more actionable signal
 * during an active incident.
 */
public final class BanListener implements Listener {

    private final BanList banList;
    private final AuditLogger auditLogger;

    public BanListener(BanList banList, AuditLogger auditLogger) {
        this.banList = banList;
        this.auditLogger = auditLogger;
    }

    @EventHandler
    public void onPreLogin(AsyncPlayerPreLoginEvent event) {
        String name = event.getName();
        banList.get(name).ifPresent(entry -> {
            event.disallow(
                    AsyncPlayerPreLoginEvent.Result.KICK_BANNED,
                    ChatColor.RED + "You are banned: " + entry.reason()
            );
            auditLogger.logAction(name, "BAN_ENFORCED", name, "ALLOWED",
                    "rejected login attempt; reason=" + entry.reason());
        });
    }
}
