package com.example.adminkit.command;

import com.example.adminkit.audit.AuditLogger;
import com.example.adminkit.security.InputValidator;
import com.example.adminkit.security.RateLimiter;
import com.example.adminkit.service.RoleService;
import org.bukkit.command.CommandSender;

public final class GrantCommand extends SecuredCommand {

    private final RoleService roleService;

    public GrantCommand(AuditLogger auditLogger, RateLimiter rateLimiter, RoleService roleService) {
        super("adminkit.grant", "GRANT", auditLogger, rateLimiter);
        this.roleService = roleService;
    }

    @Override
    protected CommandOutcome execute(CommandSender sender, String[] args) {
        if (args.length != 2) {
            return CommandOutcome.noop("-", "usage",
                    "Usage: /akgrant <player> <role>",
                    "Allowed roles: " + String.join(", ", InputValidator.allowedRoles()));
        }

        String targetName = args[0];
        RoleService.Result result = roleService.grant(targetName, args[1]);

        return switch (result.type()) {
            case INVALID_USERNAME -> CommandOutcome.deniedValidation(targetName, "malformed target username",
                    "Invalid player name format.");
            case INVALID_ROLE -> CommandOutcome.deniedValidation(targetName, "role not in allowlist: " + result.role(),
                    "Invalid role. Allowed roles: " + String.join(", ", InputValidator.allowedRoles()));
            case TARGET_OFFLINE -> CommandOutcome.deniedValidation(targetName, "target not online",
                    "Player not found or not online.");
            case SUCCESS -> {
                result.target().sendMessage("You have been granted the '" + result.role() + "' role by " + sender.getName() + ".");
                yield CommandOutcome.allowed(result.target().getName(), "role=" + result.role(),
                        "Granted role '" + result.role() + "' to " + result.target().getName());
            }
        };
    }
}
