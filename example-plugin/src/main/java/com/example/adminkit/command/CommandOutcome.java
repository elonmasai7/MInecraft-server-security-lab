package com.example.adminkit.command;

import java.util.List;

public record CommandOutcome(Status status, String target, String detail, List<String> senderMessages,
                              String actionOverride) {

    public enum Status {
        ALLOWED,
        DENIED_VALIDATION,
        NOOP
    }

    public static CommandOutcome allowed(String target, String detail, String... messages) {
        return new CommandOutcome(Status.ALLOWED, target, detail, List.of(messages), null);
    }

    public static CommandOutcome deniedValidation(String target, String detail, String... messages) {
        return new CommandOutcome(Status.DENIED_VALIDATION, target, detail, List.of(messages), null);
    }

    public static CommandOutcome noop(String target, String detail, String... messages) {
        return new CommandOutcome(Status.NOOP, target, detail, List.of(messages), null);
    }

    public CommandOutcome withAction(String action) {
        return new CommandOutcome(status, target, detail, senderMessages, action);
    }
}
