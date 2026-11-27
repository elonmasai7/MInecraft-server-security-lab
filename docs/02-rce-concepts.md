# RCE Fundamentals and Where to Practice Legally

This document explains Remote Code Execution (RCE) at a conceptual level —
what it is, the common bug classes that lead to it, and how to reason about
it when reading advisories or CVE writeups. It intentionally stays at the
concept level: no exploit code, no payloads, no working proof-of-concept
against any real system. For hands-on practice, use the legal, purpose-built
platforms linked at the end — that's what they're for, and practicing there
instead of against a live Minecraft server (yours or anyone else's) is both
safer and more legally sound.

---

## 1. What "RCE" actually means

Remote Code Execution is the class of vulnerability where an attacker who
only has the ability to send input to a system (over a network, via a file
upload, via a chat message, etc.) ends up able to make that system **execute
arbitrary instructions of the attacker's choosing**. The "remote" part just
means the attacker doesn't need prior shell access — the vulnerability itself
is the delivery mechanism.

RCE is the most severe class of vulnerability in most threat models because
it collapses every other control at once: once an attacker can execute code,
questions like "did they have permission to read this file" become moot —
they can grant themselves any permission the process already holds.

## 2. Common bug classes that lead to RCE

It helps to recognize the *shape* of these bugs rather than memorize
payloads, since the shape repeats across completely different technologies.

### Injection (command / SQL / template / log)
Untrusted input is concatenated into something that's later **interpreted**
as code or commands rather than treated as inert data. Classic SQL injection,
OS command injection (`Runtime.exec("sh -c " + userInput)`), and Log4Shell's
JNDI lookup are all members of this family: the fix is always the same
pattern — never build an interpretable string from untrusted input; use
parameterized APIs, allowlists, or disable the dangerous interpretation
feature entirely.

### Insecure deserialization
Many languages let you turn a byte stream back into a live object
(`ObjectInputStream.readObject()` in Java, `pickle.loads()` in Python, etc.).
If an attacker controls the byte stream, and the deserialization process can
be tricked into instantiating classes with dangerous side effects in their
constructors or setters ("gadget chains"), you get code execution without
ever calling `exec()` directly. Log4Shell's final stage was effectively this.

### Memory corruption (buffer overflows, use-after-free, etc.)
In unmanaged languages (C/C++), writing past the end of a buffer can
overwrite adjacent memory — including saved return addresses or function
pointers — letting an attacker redirect execution to code they control
(often code they've smuggled in via the same overflow). This class is less
common in JVM-based servers like Minecraft specifically, but it's the
dominant class in native-code CTF categories ("pwn" challenges).

### Unrestricted file upload / path traversal → code execution
If a server accepts file uploads and later executes anything in that
directory (a script, a plugin jar, a template), an attacker who can place a
file in the right location has effectively achieved RCE even without any
"traditional" exploit. This is directly relevant to Minecraft operators: an
admin panel or FTP account that lets anyone drop files into `plugins/` is a
full RCE primitive by the architecture described in `docs/01`.

### Server-Side Template Injection (SSTI) and expression language injection
Template engines (Jinja2, Freemarker, Velocity, Thymeleaf, Log4j's own
lookup syntax) sometimes evaluate expressions embedded in user-supplied
strings. If the engine's expression language is powerful enough (file I/O,
reflection, process spawning), SSTI becomes RCE. Conceptually, this is
exactly the Log4Shell mechanism again, just the general category it belongs
to.

## 3. How to reason about an RCE report

When reading an advisory, a useful mental checklist:

1. **What's the untrusted input?** (chat text, HTTP header, file content,
   username, a plugin config value?)
2. **What sink does it reach?** (a logger, a deserializer, a shell call, a
   template renderer, a dynamic class loader?)
3. **What privilege does the vulnerable process run with?** This determines
   the blast radius — a game server running as root is a much worse RCE than
   one running as an unprivileged, chrooted user.
4. **What's the actual fix?** Usually one of: stop interpreting the input as
   code, validate/allowlist it, sandbox the process, or isolate the
   privilege.

This four-step framing applies whether you're reading about Log4Shell, a
WordPress plugin CVE, or a Minecraft mod vulnerability.

## 4. Where to practice legally and safely

Do not test exploitation techniques against systems you don't own or lack
explicit written authorization to test — including public Minecraft
servers, even "just to see." The platforms below are built for exactly this
kind of hands-on learning, with intentionally vulnerable, legally sanctioned
targets:

- **OWASP** — <https://owasp.org/> — the Top 10 project
  (<https://owasp.org/www-project-top-ten/>) catalogs the most common web
  vulnerability classes; **OWASP WebGoat**
  (<https://owasp.org/www-project-webgoat/>) and **Juice Shop**
  (<https://owasp.org/www-project-juice-shop/>) are deliberately vulnerable
  applications you run locally to practice exploitation and remediation.
- **picoCTF** — <https://picoctf.org/> — a beginner-friendly, free,
  year-round CTF run by Carnegie Mellon, with a strong set of binary
  exploitation and web exploitation categories.
- **HackTheBox** — <https://www.hackthebox.com/> — hosted vulnerable
  machines and web challenges spanning beginner to advanced, including
  dedicated RCE-focused boxes and a guided "Starting Point" track.
- **TryHackMe** — <https://tryhackme.com/> — structured, guided learning
  paths (e.g., "Junior Penetration Tester") that walk through RCE,
  injection, and deserialization bugs step by step with an in-browser lab
  environment.

All four give you authorized, disposable, intentionally-vulnerable targets —
which is the right way to build the muscle memory for recognizing and
exploiting (and therefore fixing) these bug classes, without touching
systems you don't have permission to test.

## 5. Bringing it back to Minecraft

If you want to apply this knowledge directly to Minecraft server security,
the realistic, legal path is:

- Stand up your **own** local Paper/Spigot test server (see
  `example-plugin/` in this repo for a local lab you fully control).
- Review the hardening checklist in `docs/01-minecraft-server-security.md`
  and verify each item against your own server configuration.
- Use the permission-check, input-validation, and audit-logging patterns in
  `example-plugin/AdminKit` as a template for auditing your own or
  third-party plugins' command handlers.
- Practice general exploitation technique on OWASP/picoCTF/HTB/THM, then
  bring the *pattern recognition* back to reviewing Minecraft plugin code —
  not the other way around.
