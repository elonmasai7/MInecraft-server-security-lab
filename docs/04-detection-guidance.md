# Detection Guidance: Signs a Malicious Plugin Jar Was Dropped

This document is for server operators and incident responders. It assumes
the scenario described in `docs/01-minecraft-server-security.md` has
already happened at some level — an attacker got a `.jar` into `plugins/`,
whether via a compromised FTP/panel account, a supply-chain-compromised
"free premium plugin" download, an RCE in another plugin, or an insider.
The goal here is **detection and response**, not exploitation: nothing
below is a tool for gaining access, only for noticing and reacting to
access that was already gained.

## 1. Filesystem-level signals

- **Unexpected jars in `plugins/`.** Compare the directory listing against
  your known-good inventory (you should maintain one — see the hardening
  checklist in `docs/01`). Any jar you didn't install, or a known plugin's
  jar with a different file size/hash than your last known-good copy, is
  worth immediate investigation.
- **Recently modified timestamps on jars you didn't just update.** A jar's
  mtime changing outside your normal patch cadence is a strong signal.
  Track this with a simple recurring `find plugins/ -newer <marker-file>`
  job or a file-integrity monitor (AIDE, Tripwire, osquery).
- **Jars with generic or mismatched names.** `helper.jar`, `core-patch.jar`,
  `lib-update.jar`, or a jar named like a real popular plugin but a few
  bytes different in size, are classic disguises.
- **New or modified files outside `plugins/` and the world folder** —
  especially in the server's working directory root, `/tmp`, cron
  directories, or shell profile files (`.bashrc`, `.profile`) if the server
  runs as a dedicated user. A compromised plugin that achieves OS-level
  code execution will often try to establish persistence outside the
  Minecraft directory tree entirely.
- **Unexpected `.jar`, `.class`, or script files embedded inside what
  should be a plain resource folder** (e.g., inside a world's `datapacks/`
  or a plugin's own config directory) — a sign of a dropper that unpacked
  a second stage after initial execution.

## 2. Process and network-level signals

- **The Java process making outbound connections it has no reason to
  make** — to IPs/domains unrelated to Mojang/Minecraft update servers,
  your own update-check endpoints, or any legitimate plugin's known
  telemetry. This is the single most useful detection point for
  Log4Shell-style attacks specifically, since the exploit chain requires
  an outbound callback to fetch the second-stage payload (see `docs/01`,
  Section 2). **Egress filtering doesn't just prevent this — it also makes
  attempted callbacks visible in firewall/proxy logs even when they're
  blocked.**
- **Unexpected child processes spawned by the Java process** (`java` → `sh`,
  `bash`, `curl`, `wget`, `nc`, `python`, PowerShell, etc.). A Minecraft
  server process has no legitimate reason to spawn a shell or a
  download utility. Tools like `auditd` (Linux), Sysmon (Windows), or any
  EDR agent will surface this as a process-tree anomaly.
- **New listening ports opened by the Java process** that weren't there at
  last known-good baseline — a classic sign of a backdoor listener.
  `ss -tulpn` / `netstat -tulpn` compared against a baseline catches this.
- **CPU/memory usage spikes with no corresponding increase in player
  count** — could indicate crypto-mining payloads or a bot/scanning
  module riding along with the compromise.

## 3. Application/log-level signals

- **Gaps or discontinuities in AdminKit's (or any plugin's) audit log.**
  If `audit.log` has a jump in its append-only sequence, or its file size
  shrank, something tampered with it directly at the OS level — which
  itself implies filesystem-level access beyond what the Minecraft process
  alone should grant an attacker, and should be treated as a serious
  escalation, not just "the log looks weird."
- **A sudden burst of `DENIED_PERMISSION` entries** immediately followed
  by an `ALLOWED` entry for the same actor and a privileged action — this
  pattern suggests either a successful privilege-escalation exploit
  (the DENIED entries are the attacker's earlier failed attempts) or an
  attacker who obtained valid elevated credentials partway through the
  session.
- **Admin commands run from the console or by an account at times/rates
  inconsistent with that operator's normal behavior** (e.g., 3 AM local
  time for an operator who's never active then, or a burst of grants/bans
  far exceeding the rate-limit thresholds you've configured — see
  `RateLimiter`'s `DENIED_RATE_LIMIT` entries, which are themselves worth
  alerting on in aggregate, not just relying on the limiter to silently
  absorb the abuse).
- **Players being granted roles that don't match any request staff
  remember approving** — cross-reference `GRANT ALLOWED` audit entries
  against your staff's own recollection/ticket system periodically, not
  just during an active incident.
- **Unexplained plugin reloads or server restarts** in the server log,
  which can indicate an attacker trying to force a newly-dropped malicious
  plugin to load.

## 4. Minecraft-specific indicators tied to the Log4Shell case study

Since `docs/01` uses Log4Shell as its worked example, it's worth listing
the specific indicators that incident responders used to detect it in the
wild, as a concrete template for "how do you operationalize a CVE into
detection rules":

- Chat messages, player usernames, or server list ping responses
  containing the literal substring `${jndi:` (or encoded/obfuscated
  variants using nested lookups, e.g. `${${::-j}ndi:...}`, which were
  developed specifically to evade naive string-match filters). A
  detection rule should account for the variant forms, not just the
  literal string — this is also why the *actual fix* was disabling the
  lookup feature entirely (`formatMsgNoLookups`) rather than trying to
  filter every possible encoding at the WAF layer.
- Any outbound LDAP (port 389/636) or RMI connection attempt originating
  from the Minecraft server process — these protocols have no legitimate
  reason to be used by a game server at all, making them a high-confidence
  signal rather than one requiring correlation with other evidence.
- A spike in DNS queries to unfamiliar domains immediately following a
  suspicious chat message or join event — attackers often used DNS-based
  JNDI payloads purely for *detection/scanning* (to find out if a target
  was vulnerable) before attempting a full LDAP-based exploit, so DNS
  anomalies can be an earlier warning than the final-stage indicators.

## 5. Response steps, at a glance

If you find a credible indicator from the above:

1. **Isolate, don't just delete.** Take the server offline (or at minimum
   disable the game port at the firewall) before removing anything —
   deleting the jar first can destroy forensic evidence you'll want for
   understanding scope.
2. **Preserve the suspicious jar, the audit log, and system/process logs**
   covering the suspected window, on separate storage.
3. **Rotate every credential the server process could have touched** —
   RCON password, any database credentials in plugin configs, API keys,
   and the OS account's password/SSH keys if the attacker achieved
   OS-level execution.
4. **Restore from a known-good backup** predating the earliest indicator,
   rather than trying to manually "clean" a compromised install.
5. **Review the audit log and OS logs for everything the compromised
   process did** before restoration, so you know what to check for damage
   (griefed builds, exfiltrated data, persistence mechanisms planted
   elsewhere).
6. **Only after the above, patch the root cause** (update the vulnerable
   component, revoke the compromised credential's source, remove the
   malicious jar) and bring the server back online.

This mirrors standard incident-response practice generally; nothing about
Minecraft specifically changes the order of operations, only which assets
(world data, plugin configs, player accounts) you need to account for in
step 5.
