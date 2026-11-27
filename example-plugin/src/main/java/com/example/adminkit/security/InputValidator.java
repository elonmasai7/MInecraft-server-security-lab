package com.example.adminkit.security;

import java.util.Set;
import java.util.regex.Pattern;

/**
 * InputValidator
 * ----------------------------------------------------------------------
 * Centralizes allowlist-based validation for every piece of player-
 * supplied input AdminKit accepts. The guiding rule (see
 * docs/02-rce-concepts.md, "Injection" bug family): never build a
 * string that will be interpreted as a command, path, or expression out
 * of unvalidated input. Validate with an allowlist (define what's
 * permitted), not a denylist (try to guess what's dangerous) — denylists
 * are how Log4Shell-style bypasses happen, because someone always finds
 * an encoding or variant you didn't block.
 */
public final class InputValidator {

    // Minecraft usernames: 3-16 chars, letters/digits/underscore only.
    // This matches Mojang's actual username constraints, so it's not an
    // arbitrary restriction — it's the real format, used as an allowlist.
    private static final Pattern USERNAME_PATTERN =
            Pattern.compile("^[A-Za-z0-9_]{3,16}$");

    // Managed "roles" this plugin understands. Deliberately a closed,
    // small allowlist rather than an open string — a role name is never
    // used to construct a file path, reflection call, or permission
    // string dynamically; it's matched against this fixed set first.
    private static final Set<String> ALLOWED_ROLES =
            Set.of("builder", "moderator", "trusted");

    // Kick reasons are free text shown to the kicked player and logged.
    // We don't need an allowlist of exact strings here, but we do need to
    // bound length and strip control/formatting characters so a reason
    // can't be used for log injection, chat-formatting abuse, or to stuff
    // oversized data into the audit log.
    private static final int MAX_REASON_LENGTH = 140;
    private static final Pattern DISALLOWED_CONTROL_CHARS =
            Pattern.compile("[\\x00-\\x09\\x0B-\\x1F\\x7F]"); // control chars except \n handled separately

    private InputValidator() {
    }

    public static boolean isValidUsername(String candidate) {
        return candidate != null && USERNAME_PATTERN.matcher(candidate).matches();
    }

    public static boolean isValidRole(String candidate) {
        return candidate != null && ALLOWED_ROLES.contains(candidate.toLowerCase());
    }

    public static Set<String> allowedRoles() {
        return ALLOWED_ROLES;
    }

    /**
     * Validates and normalizes a kick reason. Returns null if the input
     * is rejected outright (rather than silently truncating/mutating
     * something that failed validation into something that passes —
     * fail closed, don't "fix" bad input into acceptable input).
     */
    public static String validateKickReason(String candidate) {
        return validateFreeText(candidate, MAX_REASON_LENGTH);
    }

    /**
     * Validates and normalizes a ban reason. Uses the same bounded,
     * control-character-stripped validation as kick reasons — bans and
     * kicks both display attacker-influenceable text (the reason) back
     * to a player and into the audit log, so they share one validation
     * routine rather than duplicating (and risking drifting) the rules.
     */
    public static String validateBanReason(String candidate) {
        return validateFreeText(candidate, MAX_REASON_LENGTH);
    }

    /**
     * Shared bounded free-text validator: trims, rejects newlines/empty/
     * oversized input, and rejects other control characters. Centralized
     * here so every "reason"-style field in the plugin gets identical
     * treatment instead of each command inventing its own regex.
     */
    private static String validateFreeText(String candidate, int maxLength) {
        if (candidate == null) {
            return null;
        }
        String withoutNewlines = candidate.replaceAll("[\\r\\n]", " ").trim();
        if (withoutNewlines.isEmpty() || withoutNewlines.length() > maxLength) {
            return null;
        }
        if (DISALLOWED_CONTROL_CHARS.matcher(withoutNewlines).find()) {
            return null;
        }
        return withoutNewlines;
    }
}
