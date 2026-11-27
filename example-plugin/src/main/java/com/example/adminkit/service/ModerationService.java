package com.example.adminkit.service;

import com.example.adminkit.security.InputValidator;
import com.example.adminkit.state.BanList;
import com.example.adminkit.state.FrozenPlayers;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;

import java.util.Map;

public final class ModerationService {

    public enum KickResultType {
        SUCCESS,
        INVALID_USERNAME,
        INVALID_REASON,
        TARGET_OFFLINE
    }

    public enum BanResultType {
        ADDED,
        REMOVED,
        NOT_BANNED,
        INVALID_USERNAME,
        INVALID_REASON
    }

    public enum FreezeResultType {
        FROZEN,
        UNFROZEN,
        INVALID_USERNAME,
        TARGET_OFFLINE
    }

    public record KickResult(KickResultType type, Player target, String reason) {
    }

    public record BanResult(BanResultType type, String targetName, String reason) {
    }

    public record FreezeResult(FreezeResultType type, Player target) {
    }

    private final BanList banList;
    private final FrozenPlayers frozenPlayers;

    public ModerationService(BanList banList, FrozenPlayers frozenPlayers) {
        this.banList = banList;
        this.frozenPlayers = frozenPlayers;
    }

    public KickResult kick(String targetName, String rawReason) {
        if (!InputValidator.isValidUsername(targetName)) {
            return new KickResult(KickResultType.INVALID_USERNAME, null, rawReason);
        }

        String reason = InputValidator.validateKickReason(rawReason);
        if (reason == null) {
            return new KickResult(KickResultType.INVALID_REASON, null, rawReason);
        }

        Player target = Bukkit.getPlayerExact(targetName);
        if (target == null || !target.isOnline()) {
            return new KickResult(KickResultType.TARGET_OFFLINE, null, reason);
        }

        target.kickPlayer(ChatColor.RED + "Kicked: " + reason);
        return new KickResult(KickResultType.SUCCESS, target, reason);
    }

    public BanResult addBan(String targetName, String rawReason) {
        if (!InputValidator.isValidUsername(targetName)) {
            return new BanResult(BanResultType.INVALID_USERNAME, targetName, rawReason);
        }

        String reason = InputValidator.validateBanReason(rawReason);
        if (reason == null) {
            return new BanResult(BanResultType.INVALID_REASON, targetName, rawReason);
        }

        banList.addBan(targetName, reason);

        Player online = Bukkit.getPlayerExact(targetName);
        if (online != null && online.isOnline()) {
            online.kickPlayer(ChatColor.RED + "You have been banned: " + reason);
        }

        return new BanResult(BanResultType.ADDED, targetName, reason);
    }

    public BanResult removeBan(String targetName) {
        if (!InputValidator.isValidUsername(targetName)) {
            return new BanResult(BanResultType.INVALID_USERNAME, targetName, null);
        }

        boolean removed = banList.removeBan(targetName);
        return new BanResult(removed ? BanResultType.REMOVED : BanResultType.NOT_BANNED, targetName, null);
    }

    public Map<String, BanList.Entry> listBans() {
        return banList.all();
    }

    public FreezeResult toggleFreeze(String targetName) {
        if (!InputValidator.isValidUsername(targetName)) {
            return new FreezeResult(FreezeResultType.INVALID_USERNAME, null);
        }

        Player target = Bukkit.getPlayerExact(targetName);
        if (target == null || !target.isOnline()) {
            return new FreezeResult(FreezeResultType.TARGET_OFFLINE, null);
        }

        if (frozenPlayers.isFrozen(target.getUniqueId())) {
            frozenPlayers.unfreeze(target.getUniqueId());
            return new FreezeResult(FreezeResultType.UNFROZEN, target);
        }

        frozenPlayers.freeze(target.getUniqueId());
        return new FreezeResult(FreezeResultType.FROZEN, target);
    }
}
