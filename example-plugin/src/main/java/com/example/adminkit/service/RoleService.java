package com.example.adminkit.service;

import com.example.adminkit.security.InputValidator;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

public final class RoleService {

    public enum ResultType {
        SUCCESS,
        INVALID_USERNAME,
        INVALID_ROLE,
        TARGET_OFFLINE
    }

    public record Result(ResultType type, Player target, String role) {
    }

    public Result grant(String targetName, String role) {
        if (!InputValidator.isValidUsername(targetName)) {
            return new Result(ResultType.INVALID_USERNAME, null, role);
        }

        String normalizedRole = role == null ? null : role.toLowerCase();
        if (!InputValidator.isValidRole(normalizedRole)) {
            return new Result(ResultType.INVALID_ROLE, null, normalizedRole);
        }

        Player target = Bukkit.getPlayerExact(targetName);
        if (target == null || !target.isOnline()) {
            return new Result(ResultType.TARGET_OFFLINE, null, normalizedRole);
        }

        applyRole(target, normalizedRole);
        return new Result(ResultType.SUCCESS, target, normalizedRole);
    }

    private void applyRole(Player target, String role) {
        target.sendMessage(org.bukkit.ChatColor.GRAY + "[AdminKit] role-application hook called for: " + role);
    }
}
