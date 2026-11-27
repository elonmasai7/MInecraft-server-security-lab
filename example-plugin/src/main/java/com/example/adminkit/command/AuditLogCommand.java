package com.example.adminkit.command;

import com.example.adminkit.audit.AuditLogger;
import com.example.adminkit.security.RateLimiter;
import org.bukkit.command.CommandSender;

import java.util.ArrayList;
import java.util.List;

public final class AuditLogCommand extends SecuredCommand {

    private static final int DEFAULT_COUNT = 10;
    private static final int MAX_COUNT = 100;

    private final AuditLogger auditLogger;

    public AuditLogCommand(AuditLogger auditLogger, RateLimiter rateLimiter) {
        super("adminkit.audit.view", "AUDIT_VIEW", auditLogger, rateLimiter);
        this.auditLogger = auditLogger;
    }

    @Override
    protected CommandOutcome execute(CommandSender sender, String[] args) {
        int count = DEFAULT_COUNT;

        if (args.length >= 1) {
            try {
                count = Integer.parseInt(args[0]);
            } catch (NumberFormatException e) {
                return CommandOutcome.deniedValidation("-", "non-numeric count", "Count must be a number.");
            }
            if (count < 1 || count > MAX_COUNT) {
                return CommandOutcome.deniedValidation("-", "count out of range",
                        "Count must be between 1 and " + MAX_COUNT + ".");
            }
        }

        List<String> entries = auditLogger.tail(count);
        List<String> messages = new ArrayList<>();
        messages.add("--- AdminKit audit log (last " + entries.size() + ") ---");
        messages.addAll(entries);

        return new CommandOutcome(CommandOutcome.Status.ALLOWED, "-", "count=" + count, messages, null);
    }
}
