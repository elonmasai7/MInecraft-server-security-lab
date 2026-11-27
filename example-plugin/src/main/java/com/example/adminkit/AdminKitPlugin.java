package com.example.adminkit;

import com.example.adminkit.audit.AuditLogger;
import com.example.adminkit.commands.AuditLogCommand;
import com.example.adminkit.commands.BanCommand;
import com.example.adminkit.commands.FreezeCommand;
import com.example.adminkit.commands.GrantCommand;
import com.example.adminkit.commands.KickCommand;
import com.example.adminkit.listeners.BanListener;
import com.example.adminkit.listeners.FreezeListener;
import com.example.adminkit.security.RateLimiter;
import com.example.adminkit.state.BanList;
import com.example.adminkit.state.FrozenPlayers;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * AdminKitPlugin
 * ----------------------------------------------------------------------
 * This is a deliberately small, deliberately *boring* admin-command
 * plugin. Its purpose is not to add features — it's to demonstrate, in
 * real working code, the three controls that most privilege-escalation
 * and RCE-adjacent Minecraft plugin vulnerabilities are missing:
 *
 *   1. Explicit permission checks on every privileged command
 *      (never assume Bukkit's command framework already handled it —
 *      we check again inside the executor, defense in depth).
 *   2. Strict input validation / allowlisting on every argument
 *      (never pass raw player-supplied strings into anything that
 *      resembles a sink: file paths, process calls, reflection,
 *      dynamic class loading, etc.)
 *   3. Tamper-evident audit logging of every privileged action,
 *      written to a location separate from the normal server log,
 *      so a compromise attempt leaves a trail that survives
 *      console-log tampering by a lower-privileged process.
 *
 * See docs/01-minecraft-server-security.md for the architectural
 * reasoning behind why plugins need these controls in the first place
 * (plugins run unsandboxed in the server JVM).
 */
public final class AdminKitPlugin extends JavaPlugin {

    private AuditLogger auditLogger;
    private RateLimiter rateLimiter;
    private BanList banList;
    private FrozenPlayers frozenPlayers;

    @Override
    public void onEnable() {
        // Audit log lives in the plugin's own data folder, NOT the shared
        // server log. This matters: if an attacker gains enough access to
        // tamper with console/server logs, a separate append-only file
        // under restrictive OS file permissions is harder to erase
        // silently, and gives incident responders a second source of
        // truth to cross-reference.
        Path dataFolder = getDataFolder().toPath();
        try {
            Files.createDirectories(dataFolder);
        } catch (IOException e) {
            getLogger().severe("Could not create plugin data folder: " + e.getMessage());
        }

        Path auditLogPath = dataFolder.resolve("audit.log");
        this.auditLogger = new AuditLogger(auditLogPath, getLogger());

        // Shared rate limiter instance so that /akgrant and /akkick can't
        // be used together to exceed a single operator's overall action
        // budget. Window and limit are intentionally conservative defaults
        // for a security-sensitive command set; tune via config if needed.
        this.rateLimiter = new RateLimiter(/* maxActions */ 10, /* windowSeconds */ 60);

        // Persistent ban store, kept in the plugin's own data folder
        // alongside the audit log (see BanList's class doc for format).
        this.banList = new BanList(dataFolder.resolve("bans.tsv"), getLogger());

        // In-memory only; see FrozenPlayers class doc for why this
        // deliberately does not persist across restarts.
        this.frozenPlayers = new FrozenPlayers();

        getCommand("akgrant").setExecutor(new GrantCommand(auditLogger, rateLimiter));
        getCommand("akkick").setExecutor(new KickCommand(auditLogger, rateLimiter));
        getCommand("akauditlog").setExecutor(new AuditLogCommand(auditLogger));
        getCommand("akban").setExecutor(new BanCommand(auditLogger, rateLimiter, banList));
        getCommand("akfreeze").setExecutor(new FreezeCommand(auditLogger, rateLimiter, frozenPlayers));

        getServer().getPluginManager().registerEvents(new FreezeListener(frozenPlayers), this);
        getServer().getPluginManager().registerEvents(new BanListener(banList, auditLogger), this);

        auditLogger.logSystemEvent("AdminKit enabled.");
        getLogger().info("AdminKit enabled. Audit log: " + auditLogPath);
    }

    @Override
    public void onDisable() {
        if (auditLogger != null) {
            auditLogger.logSystemEvent("AdminKit disabled.");
            auditLogger.close();
        }
    }
}
