package com.example.adminkit.security;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for InputValidator's allowlist logic.
 *
 * These tests exist specifically to make the validation rules from
 * docs/02-rce-concepts.md concrete and checkable: every "this kind of
 * input should be rejected" claim in this class has a corresponding
 * assertion here, so a future change to the regex/length rules can't
 * silently weaken validation without a test failing.
 */
class InputValidatorTest {

    // -------------------- username validation --------------------

    @ParameterizedTest
    @ValueSource(strings = {
            "Steve",            // normal name
            "Alex_123",         // underscore + digits
            "abc",              // minimum length (3)
            "A1234567890123B"   // near max length
    })
    void validUsernamesAreAccepted(String username) {
        assertTrue(InputValidator.isValidUsername(username),
                "expected '" + username + "' to be accepted as a valid username");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",                     // empty
            "ab",                   // too short (2 chars)
            "ThisNameIsWayTooLong", // too long (>16 chars)
            "bad name",             // space not allowed
            "bad;name",             // punctuation not allowed
            "bad\nname",            // embedded newline (log-injection attempt)
            "${jndi:ldap://x}",     // JNDI-lookup-shaped string, must NOT be
                                    // treated as a valid "name" anywhere
            "../../etc/passwd",     // path traversal shaped string
    })
    void invalidUsernamesAreRejected(String username) {
        assertFalse(InputValidator.isValidUsername(username),
                "expected '" + username + "' to be rejected as an invalid username");
    }

    @Test
    void nullUsernameIsRejected() {
        assertFalse(InputValidator.isValidUsername(null));
    }

    // -------------------- role validation --------------------

    @ParameterizedTest
    @ValueSource(strings = {"builder", "moderator", "trusted", "BUILDER", "Moderator"})
    void allowedRolesAreAcceptedCaseInsensitively(String role) {
        assertTrue(InputValidator.isValidRole(role));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "admin",               // not in the allowlist, even though it sounds plausible
            "owner",
            "builder; DROP TABLE", // injection-shaped attempt
            "",
            "   builder",          // leading whitespace should not fuzzy-match
    })
    void disallowedRolesAreRejected(String role) {
        assertFalse(InputValidator.isValidRole(role));
    }

    @Test
    void nullRoleIsRejected() {
        assertFalse(InputValidator.isValidRole(null));
    }

    // -------------------- kick / ban reason validation --------------------

    @Test
    void normalReasonIsAcceptedAndTrimmed() {
        String result = InputValidator.validateKickReason("  griefing spawn  ");
        assertEquals("griefing spawn", result);
    }

    @Test
    void emptyReasonIsRejected() {
        assertNull(InputValidator.validateKickReason("   "));
    }

    @Test
    void nullReasonIsRejected() {
        assertNull(InputValidator.validateKickReason(null));
    }

    @Test
    void oversizedReasonIsRejected() {
        String tooLong = "x".repeat(141); // MAX_REASON_LENGTH is 140
        assertNull(InputValidator.validateKickReason(tooLong));
    }

    @Test
    void maxLengthReasonIsAccepted() {
        String exactlyMax = "x".repeat(140);
        assertEquals(exactlyMax, InputValidator.validateKickReason(exactlyMax));
    }

    @Test
    void embeddedNewlineIsStrippedNotRejected() {
        // Newlines are normalized to spaces (not an outright rejection),
        // specifically so a log line can never contain an embedded
        // newline that could be used to forge additional fake log
        // entries (see AuditLogger's log-injection comment).
        String result = InputValidator.validateKickReason("line one\nline two");
        assertEquals("line one line two", result);
    }

    @Test
    void controlCharactersAreRejected() {
        String withControlChar = "bad" + (char) 0x07 + "reason"; // BEL character
        assertNull(InputValidator.validateKickReason(withControlChar));
    }

    @Test
    void banReasonUsesSameRulesAsKickReason() {
        assertEquals("spamming chat", InputValidator.validateBanReason("spamming chat"));
        assertNull(InputValidator.validateBanReason(""));
        assertNull(InputValidator.validateBanReason("x".repeat(141)));
    }
}
