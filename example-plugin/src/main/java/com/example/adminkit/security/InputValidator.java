package com.example.adminkit.security;

import java.util.Set;
import java.util.regex.Pattern;

public final class InputValidator {

    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[A-Za-z0-9_]{3,16}$");

    private static final Set<String> ALLOWED_ROLES = Set.of("builder", "moderator", "trusted");

    private static final int MAX_REASON_LENGTH = 140;
    private static final Pattern DISALLOWED_CONTROL_CHARS = Pattern.compile("[\\x00-\\x09\\x0B-\\x1F\\x7F]");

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

    public static String validateKickReason(String candidate) {
        return validateFreeText(candidate, MAX_REASON_LENGTH);
    }

    public static String validateBanReason(String candidate) {
        return validateFreeText(candidate, MAX_REASON_LENGTH);
    }

    private static String validateFreeText(String candidate, int maxLength) {
        if (candidate == null) {
            return null;
        }
        String normalized = candidate.replaceAll("[\\r\\n]", " ").trim();
        if (normalized.isEmpty() || normalized.length() > maxLength) {
            return null;
        }
        if (DISALLOWED_CONTROL_CHARS.matcher(normalized).find()) {
            return null;
        }
        return normalized;
    }
}
