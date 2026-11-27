package com.example.adminkit.listeners;

import com.example.adminkit.audit.AuditLogger;
import com.example.adminkit.state.BanList;
import org.bukkit.ChatColor;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;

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
            event.disallow(AsyncPlayerPreLoginEvent.Result.KICK_BANNED, ChatColor.RED + "You are banned: " + entry.reason());
            auditLogger.logAction(name, "BAN_ENFORCED", name, "ALLOWED", "rejected login attempt; reason=" + entry.reason());
        });
    }
}
