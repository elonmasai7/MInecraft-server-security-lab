package com.example.adminkit;

import com.example.adminkit.audit.AuditLogger;
import com.example.adminkit.command.AuditLogCommand;
import com.example.adminkit.command.BanCommand;
import com.example.adminkit.command.FreezeCommand;
import com.example.adminkit.command.GrantCommand;
import com.example.adminkit.command.KickCommand;
import com.example.adminkit.guide.GuideCommand;
import com.example.adminkit.listeners.BanListener;
import com.example.adminkit.listeners.FreezeListener;
import com.example.adminkit.security.RateLimiter;
import com.example.adminkit.service.ModerationService;
import com.example.adminkit.service.RoleService;
import com.example.adminkit.state.BanList;
import com.example.adminkit.state.FrozenPlayers;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class AdminKitPlugin extends JavaPlugin {

    private AuditLogger auditLogger;

    @Override
    public void onEnable() {
        Path dataFolder = getDataFolder().toPath();
        createDataFolder(dataFolder);

        auditLogger = new AuditLogger(dataFolder.resolve("audit.log"), getLogger());
        RateLimiter rateLimiter = new RateLimiter(10, 60);

        BanList banList = new BanList(dataFolder.resolve("bans.tsv"), getLogger());
        FrozenPlayers frozenPlayers = new FrozenPlayers();

        RoleService roleService = new RoleService();
        ModerationService moderationService = new ModerationService(banList, frozenPlayers);

        getCommand("akgrant").setExecutor(new GrantCommand(auditLogger, rateLimiter, roleService));
        getCommand("akkick").setExecutor(new KickCommand(auditLogger, rateLimiter, moderationService));
        getCommand("akban").setExecutor(new BanCommand(auditLogger, rateLimiter, moderationService));
        getCommand("akfreeze").setExecutor(new FreezeCommand(auditLogger, rateLimiter, moderationService));
        getCommand("akauditlog").setExecutor(new AuditLogCommand(auditLogger, rateLimiter));
        getCommand("akguide").setExecutor(new GuideCommand(auditLogger, rateLimiter));

        getServer().getPluginManager().registerEvents(new FreezeListener(frozenPlayers), this);
        getServer().getPluginManager().registerEvents(new BanListener(banList, auditLogger), this);

        auditLogger.logSystemEvent("AdminKit enabled.");
    }

    @Override
    public void onDisable() {
        if (auditLogger != null) {
            auditLogger.logSystemEvent("AdminKit disabled.");
            auditLogger.close();
        }
    }

    private void createDataFolder(Path dataFolder) {
        try {
            Files.createDirectories(dataFolder);
        } catch (IOException e) {
            getLogger().severe("Could not create plugin data folder: " + e.getMessage());
        }
    }
}
