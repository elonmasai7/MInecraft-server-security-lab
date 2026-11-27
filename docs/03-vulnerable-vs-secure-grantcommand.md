# Anatomy of an Account-Takeover Bug: Vulnerable vs. Secure `GrantCommand`

This document walks through a **hypothetical, deliberately broken** version
of `GrantCommand` — the privilege-grant command from `example-plugin/` —
and compares it line by line against the real, secure implementation
shipped in this repo. The goal is to make the account-takeover bug class
concrete without ever shipping a working exploit: the "vulnerable" code
below is shown only as a short, inert snippet for contrast, not as a
runnable tool, and it's missing exactly one thing on purpose.

## The scenario

`/akgrant <player> <role>` lets an operator give another player a managed
role (e.g., "trusted", "moderator"). This is exactly the kind of command
that, if it has a gap in its authorization logic, becomes a **privilege
escalation / account-takeover primitive**: anyone who can trigger the
command can make themselves (or an accomplice) more powerful than the
server operator intended.

## The vulnerable version

```java
// VULNERABLE — for illustration only, do not use.
public final class VulnerableGrantCommand implements CommandExecutor {

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length != 2) {
            sender.sendMessage("Usage: /akgrant <player> <role>");
            return true;
        }

        Player target = Bukkit.getPlayerExact(args[0]);
        String role = args[1];

        if (target != null) {
            applyRole(target, role);
            sender.sendMessage("Granted role '" + role + "' to " + target.getName());
        }
        return true;
    }
}
```

This compiles. It "works" in the sense that it does what a cooperative
admin typing the command wants. It also has **no authorization check at
all** — any player who can type a slash command, including a brand-new,
unprivileged player, can run `/akgrant ThemSelves moderator` and grant
themselves a privileged role.

Note also the second gap, easy to miss next to the first: `role` is passed
straight into `applyRole()` with no validation. Even once you add a
permission check, if `applyRole()` ever does something like build a
permission-node string, a file path, or a reflective lookup out of `role`
directly, an attacker who *does* have legitimate access to the command (a
lower-trust moderator, say) could still supply a crafted role string to
reach functionality the command was never meant to expose — a second,
independent failure mode layered on top of the first.

## Why this is "account takeover," specifically

"Account takeover" usually implies stealing credentials, but privilege
escalation achieves the same practical outcome without ever touching a
password: the attacker ends up controlling an account (their own, or one
they've compromised some other way) that now has permissions it shouldn't
have. On a Minecraft server, a role like "moderator" or "trusted" is often
wired into a permissions plugin that grants real power — kicking players,
accessing restricted areas, bypassing anti-grief protections. A missing
permission check on the *command that grants that role* means the role
system's entire trust model collapses to "anyone who can type a command,"
regardless of how carefully the roles themselves are configured elsewhere.

## The secure version, and what each addition closes

Here is the real implementation from `example-plugin/`, annotated to show
exactly which addition closes which gap. In the shipped code the
permission check and rate-limit check live once, in the shared
`SecuredCommand` base class (`command/SecuredCommand.java`), rather than
being repeated in every command — the snippet below inlines that shared
logic for readability, so you can see all four controls in one place
(full files: `command/SecuredCommand.java`, `command/GrantCommand.java`,
`service/RoleService.java`):

```java
@Override
public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {

    // FIX 1 — closes the missing-authorization gap directly.
    // Checked explicitly here, not just relied upon via plugin.yml,
    // so the control holds even if something else invokes this
    // executor directly.
    if (!sender.hasPermission("adminkit.grant")) {
        sender.sendMessage(ChatColor.RED + "You do not have permission to do that.");
        auditLogger.logAction(senderName(sender), "GRANT", "-", "DENIED_PERMISSION",
                "sender lacked adminkit.grant");
        return true;
    }

    // FIX 2 — closes an availability/abuse gap: without this, a
    // *legitimately permitted* account (compromised, or just careless)
    // could still hammer this command at machine speed.
    if (!rateLimiter.tryAcquire(senderName(sender))) {
        sender.sendMessage(ChatColor.RED + "Rate limit exceeded. Try again shortly.");
        auditLogger.logAction(senderName(sender), "GRANT", "-", "DENIED_RATE_LIMIT",
                "actor exceeded action budget");
        return true;
    }

    // ... usage/arg-count check omitted here for brevity ...

    String targetName = args[0];
    String role = args[1].toLowerCase();

    // FIX 3 — closes the unvalidated-argument gap. Both arguments are
    // checked against strict allowlists BEFORE either is used for
    // anything, and the role check in particular prevents the role
    // string from ever reaching applyRole() in a form that wasn't
    // explicitly pre-approved.
    if (!InputValidator.isValidUsername(targetName)) {
        sender.sendMessage(ChatColor.RED + "Invalid player name format.");
        auditLogger.logAction(senderName(sender), "GRANT", targetName, "DENIED_VALIDATION",
                "malformed target username");
        return true;
    }
    if (!InputValidator.isValidRole(role)) {
        sender.sendMessage(ChatColor.RED + "Invalid role. Allowed roles: "
                + String.join(", ", InputValidator.allowedRoles()));
        auditLogger.logAction(senderName(sender), "GRANT", targetName, "DENIED_VALIDATION",
                "role not in allowlist: " + role);
        return true;
    }

    // ... online-check and applyRole() call ...

    // FIX 4 — closes the visibility gap. Even if every other control
    // somehow failed, a successful grant is still recorded, so an
    // unauthorized privilege change can't go unnoticed indefinitely.
    auditLogger.logAction(senderName(sender), "GRANT", target.getName(), "ALLOWED",
            "role=" + role);
    return true;
}
```

| Gap in the vulnerable version | Fix in the secure version | What it prevents |
|---|---|---|
| No permission check at all | `sender.hasPermission("adminkit.grant")` checked first, before any side effect | Any player self-granting privileged roles — the core account-takeover vector |
| `role` passed to `applyRole()` unvalidated | `InputValidator.isValidRole(role)` against a fixed, closed allowlist | A permitted-but-lower-trust user (or malformed client input) reaching unintended behavior via a crafted role string |
| `target` name never validated | `InputValidator.isValidUsername(targetName)` against Mojang's actual username format | Malformed/control-character input reaching downstream systems (chat, logs, permission APIs) |
| No logging of the action | `auditLogger.logAction(...)` on every branch (denied-permission, denied-validation, denied-rate-limit, and allowed) | A successful or attempted privilege change going completely unnoticed |
| No throughput limit | `rateLimiter.tryAcquire(...)` | A compromised-but-technically-authorized account (or buggy script) abusing the command at machine speed |

## The general pattern

Notice that none of the four fixes are Minecraft-specific. The same four
questions apply to *any* privileged command, in any application:

1. **Is the caller authorized to do this, checked explicitly, right here?**
2. **Is every argument validated against an allowlist before it's used for
   anything?**
3. **Is the action logged somewhere an attacker can't quietly erase?**
4. **Is there a limit on how fast this can be triggered?**

A command missing #1 is a direct authorization bypass. A command missing
#2 is one step away from an injection vulnerability (see
`docs/02-rce-concepts.md`, "Injection" bug family) the moment the
unvalidated value reaches a sink. A command missing #3 turns an incident
into a guessing game. A command missing #4 turns a legitimate account into
a force multiplier for whoever controls it.

When reviewing any admin-capable command — in this plugin, in a plugin
you're evaluating before installing it, or in your own code — walking
through this same four-question checklist is the practical takeaway from
this exercise.
