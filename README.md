# Minecraft Server Security — Reference Lab

**Author / creator:** [elonmasai7](https://github.com/elonmasai7)

A local, defensive-security teaching kit covering Minecraft/Spigot/Paper
server security. This is written for **blue team / secure-development
learning**: understanding real vulnerability classes (using Log4Shell as a
worked case study) and practicing secure coding patterns in a real, working
plugin you build and run yourself.

## What's deliberately *not* here

This kit does not include, and will not include, a working exploit payload,
a command-and-control (C2) shell, or any other live offensive tool. A
"Minecraft C2 shell" is a functional remote-access backdoor — the same
artifact whether it's labeled a demo, a red-team tool, or a CTF writeup —
and isn't something to hand out. What's provided instead covers the
legitimate ground this kind of request is usually really after:

- **How the vulnerability class works**, in enough technical depth to
  understand advisories, write detection rules, and review code for the
  same bug pattern (`docs/01`, `docs/02`).
- **A real, running plugin** (`example-plugin/`) that demonstrates the
  *defensive* patterns — permission checks, input validation, audit
  logging, rate limiting — that prevent exactly this class of
  privilege-escalation / account-takeover bug.
- **Links to legal, purpose-built platforms** (OWASP, picoCTF, HackTheBox,
  TryHackMe) where hands-on exploitation practice belongs.

## Contents

```
docs/
  01-minecraft-server-security.md         Plugin loading model, Log4Shell case study, hardening checklist
  02-rce-concepts.md                      RCE fundamentals, bug classes, legal practice platforms
  03-vulnerable-vs-secure-grantcommand.md Line-by-line account-takeover bug walkthrough (no working exploit)
  04-detection-guidance.md                Log/filesystem/network signatures of a dropped malicious plugin jar
example-plugin/
  pom.xml                                 Maven build (Spigot API, Java 17, JUnit 5)
  src/main/java/com/example/adminkit/
    AdminKitPlugin.java                   Composition root: builds services, wires commands/listeners
    command/SecuredCommand.java           Template-method base: permission check -> rate limit -> audit log
    command/CommandOutcome.java           Immutable result type returned by every command's execute()
    command/GrantCommand.java             Thin controller: parses args, delegates to RoleService
    command/KickCommand.java              Thin controller: parses args, delegates to ModerationService
    command/BanCommand.java               Subcommand dispatcher (add/remove/list) over ModerationService
    command/FreezeCommand.java            Thin controller: parses args, delegates to ModerationService
    command/AuditLogCommand.java          Thin controller over AuditLogger.tail()
    service/RoleService.java              Business logic for granting roles (validation + lookup + effect)
    service/ModerationService.java        Business logic for kick/ban/freeze (validation + lookup + effect)
    security/InputValidator.java          Allowlist-based input validation
    security/RateLimiter.java             Sliding-window rate limiting
    audit/AuditLogger.java                Append-only, tamper-resistant audit logging
    state/BanList.java                    File-backed ban-list storage
    state/FrozenPlayers.java              In-memory freeze-state registry
    guide/GuideCommand.java               /akguide — interactive, topic-based security guidance
    guide/GuideContent.java               The guide's topic text, kept separate from command plumbing
    listeners/FreezeListener.java         Enforces freeze state against movement
    listeners/BanListener.java            Enforces ban list at pre-login
  src/test/java/com/example/adminkit/security/
    InputValidatorTest.java               Unit tests exercising the allowlist rules
    RateLimiterTest.java                  Unit tests exercising the sliding-window limiter
  src/main/resources/plugin.yml           Command + permission manifest
```

### Architecture notes

Commands are intentionally thin: each one parses arguments and delegates
to a service (`RoleService`, `ModerationService`) that owns validation,
lookup, and the actual effect, returning a small immutable result record.
The permission check, rate-limit check, and audit logging that every
privileged command needs are implemented exactly once, in
`SecuredCommand`, using a template-method pattern — concrete commands
only implement `execute(...)` and return a `CommandOutcome`. This keeps
the control logic in one place instead of copy-pasted across five
commands, so a change to how permissions or auditing work happens once,
not five times.

### `/akguide` — guidance, not just examples

`/akguide` (and `/akguide <topic>`) surfaces the same security reasoning
behind this plugin's design — permissions, validation, auditing,
rate-limiting, bans, freezing, and the Log4Shell lesson — as short,
in-game guidance text, independent of reading any particular command's
source. It's meant for walking an admin through *why* a control exists
without needing to go read `GrantCommand.java`; the code docs
(`docs/03`) remain for whoever wants the line-by-line version.

## Quick start: build and run locally

### 1. Build the plugin

Requires JDK 17+ and Maven.

```bash
cd example-plugin
mvn package
```

This produces `target/adminkit-1.0.0.jar`. The Spigot API dependency is
`provided` scope, so the jar expects to run inside an actual Spigot/Paper
server — it is not a standalone executable.

`mvn package` also runs the unit test suite (`InputValidatorTest`,
`RateLimiterTest`) as part of the build. To run just the tests:

```bash
mvn test
```

These tests cover the pure-Java validation/rate-limiting logic directly
(no mock server needed) — see each test file's class comment for what
specific security property each test is checking.

### 2. Set up a local test server

Do this entirely on your own machine, never against a server you don't
operate:

1. Download a PaperMC server jar for Minecraft 1.20.4 from
   <https://papermc.io/downloads> into a fresh local directory, e.g.
   `~/mc-test-server/paper.jar`.
2. Run it once to generate `eula.txt`, then edit that file to set
   `eula=true` (only after reading and agreeing to Mojang's EULA).
3. Copy `target/adminkit-1.0.0.jar` into `~/mc-test-server/plugins/`, and
   note its checksum (`sha256sum target/adminkit-1.0.0.jar`) — comparing a
   plugin jar's checksum against a known-good value before trusting it is
   exactly the supply-chain habit covered in `docs/01`'s hardening
   checklist and `docs/04`'s detection guidance.
4. Start the server:
   ```bash
   java -Dlog4j2.formatMsgNoLookups=true -jar paper.jar nogui
   ```
   (Modern Paper builds already bundle a patched Log4j, but passing this
   flag is a zero-cost habit — see `docs/01` section 3.)
5. Connect with a local Minecraft client pointed at `localhost`, or use
   the server console directly, and test the commands:
   ```
   /akgrant <yourname> trusted
   /akkick <somebot> testing the reason validator
   /akban add <somebot> repeated griefing
   /akban list
   /akfreeze <somebot>
   /akauditlog 20
   /akguide
   /akguide permissions
   ```
6. Inspect `~/mc-test-server/plugins/AdminKit/audit.log` to see the audit
   trail these actions produced, and `~/mc-test-server/plugins/AdminKit/bans.tsv`
   to see the persisted ban list.

### 3. Exercise the controls

Try to break your own build, locally, to see the controls work:

- Run a command as a non-op player (or temporarily deop yourself) →
  confirm you get `DENIED_PERMISSION` in the audit log, not a stack
  trace or silent success.
- Try `/akgrant Steve not_a_real_role` → confirm `DENIED_VALIDATION`.
- Try a kick or ban reason longer than 140 characters, or containing a
  newline → confirm it's rejected rather than silently truncated/accepted.
- Spam a command past the rate limit → confirm `DENIED_RATE_LIMIT`
  appears once the budget is exceeded.
- Ban yourself with a throwaway test account, then try to reconnect →
  confirm you're rejected at login and a `BAN_ENFORCED` entry appears in
  the audit log.
- Freeze a test account and try to walk → confirm movement is blocked;
  unfreeze and confirm both the `FREEZE` and `UNFREEZE` events appear in
  the audit log (not just one direction).
- Run `mvn test` and read through `InputValidatorTest` /
  `RateLimiterTest` to see the same rules exercised as automated
  assertions rather than manual clicking.

For the account-takeover bug class specifically, read
`docs/03-vulnerable-vs-secure-grantcommand.md` alongside
`GrantCommand.java` — it walks through exactly which line closes which
gap. For what to look for if a real malicious plugin ever does get
dropped onto a server you manage, see `docs/04-detection-guidance.md`.

That loop — read the hardening theory, then verify each control actually
fires against your own local server — is the intended use of this kit.
