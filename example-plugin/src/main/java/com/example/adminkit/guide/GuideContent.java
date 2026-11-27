package com.example.adminkit.guide;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class GuideContent {

    private static final Map<String, List<String>> TOPICS = buildTopics();

    public static List<String> topicNames() {
        return List.copyOf(TOPICS.keySet());
    }

    public static List<String> topic(String name) {
        return TOPICS.get(name.toLowerCase());
    }

    private static Map<String, List<String>> buildTopics() {
        Map<String, List<String>> topics = new LinkedHashMap<>();

        topics.put("permissions", List.of(
                "Every privileged command checks sender.hasPermission(...) explicitly,",
                "even though plugin.yml already declares the required node.",
                "That redundancy is deliberate: plugin.yml enforcement can be bypassed",
                "if another plugin calls this executor directly, so the command checks again."
        ));

        topics.put("validation", List.of(
                "Arguments are matched against fixed allowlists before use, not denylists.",
                "A username must match Mojang's actual format; a role must be one of a",
                "closed, known set. Reject and report on failure rather than trying to",
                "repair malformed input into something that happens to pass."
        ));

        topics.put("auditing", List.of(
                "Every branch of every privileged command writes an audit entry:",
                "denied-permission, denied-validation, denied-rate-limit, and allowed.",
                "The log lives outside the normal server log so it survives log rotation",
                "policies that were never designed with security review in mind."
        ));

        topics.put("rate-limiting", List.of(
                "A shared sliding-window limiter caps how fast any single actor can",
                "trigger privileged commands. This defends against a legitimately",
                "authorized account being used at machine speed, whether by a compromise",
                "or a careless script, not just against unauthorized callers."
        ));

        topics.put("bans", List.of(
                "Bans are enforced as early as possible in the connection sequence,",
                "before a player object exists server-side, so a banned identity never",
                "consumes a slot or triggers other plugins' join-event side effects.",
                "Every rejected login attempt by a banned name is itself audit-logged."
        ));

        topics.put("freezing", List.of(
                "Freezing is a toggle, not a one-shot action, so both directions —",
                "freezing and unfreezing — are independently audit-logged.",
                "State is kept in memory only and does not survive a restart,",
                "because freezing is meant as a short staff-response hold, not a punishment."
        ));

        topics.put("log4shell", List.of(
                "Minecraft's exposure to Log4Shell came from logging untrusted text",
                "(chat, usernames) through a logger that evaluated embedded lookups.",
                "The lesson generalizes: logging is not a trust boundary, and any sink",
                "that interprets a string as more than inert text needs the same scrutiny."
        ));

        return topics;
    }
}
