package com.example.adminkit.guide;

import com.example.adminkit.audit.AuditLogger;
import com.example.adminkit.command.CommandOutcome;
import com.example.adminkit.command.SecuredCommand;
import com.example.adminkit.security.RateLimiter;
import org.bukkit.command.CommandSender;

import java.util.ArrayList;
import java.util.List;

public final class GuideCommand extends SecuredCommand {

    public GuideCommand(AuditLogger auditLogger, RateLimiter rateLimiter) {
        super("adminkit.guide", "GUIDE", auditLogger, rateLimiter);
    }

    @Override
    protected boolean requiresRateLimit() {
        return false;
    }

    @Override
    protected CommandOutcome execute(CommandSender sender, String[] args) {
        if (args.length == 0) {
            List<String> messages = new ArrayList<>();
            messages.add("AdminKit guide topics:");
            for (String topic : GuideContent.topicNames()) {
                messages.add("  /akguide " + topic);
            }
            return new CommandOutcome(CommandOutcome.Status.ALLOWED, "-", "listed topics", messages, null);
        }

        String requested = args[0].toLowerCase();
        List<String> content = GuideContent.topic(requested);

        if (content == null) {
            return CommandOutcome.deniedValidation("-", "unknown topic: " + requested,
                    "Unknown topic. Run /akguide with no arguments to see available topics.");
        }

        List<String> messages = new ArrayList<>();
        messages.add("--- " + requested + " ---");
        messages.addAll(content);

        return new CommandOutcome(CommandOutcome.Status.ALLOWED, "-", "topic=" + requested, messages, null);
    }
}
