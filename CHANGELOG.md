# Changelog

All notable changes to NetTools. The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and versions follow [Semantic Versioning](https://semver.org/).

## [Unreleased]

## [1.6.1] - 2026-12-24

### Fixed
- Traceroute no longer waits several seconds per hop when a router's reverse DNS is slow or silent; a name lookup now gives up after 1.5 seconds.
- Stopping a run no longer reports a spurious error: My IP no longer shows "unavailable", and Whois no longer shows "RDAP query failed" and falls back to whois, after you press Stop.
- Network info no longer crashes on Android 8 and 9; the downlink/uplink estimates now only appear on Android 10 and later.
- Settings — theme, defaults and User-Agent — are now included in backup and device transfer, like history and favorites.
- Deleting a history entry from its detail screen now offers Undo, like in the history list.
- The saved theme is applied before the first frame, so dark mode no longer flashes light on launch.
- Stopping and immediately starting a run can no longer let the old run overwrite the new run's output and running state.
- RDAP registry servers are only contacted over HTTPS, and Whois no longer mistakes near-IP strings (like 999.1.1.1) for IP addresses.

## [1.6.0] - 2026-12-14

### Changed
- No animations: screens switch at once instead of cross-fading, Options opens and closes at once, list items no longer slide into place, Find jumps straight to each match, snackbars appear without fading, and the address/host-name panel appears without sliding up.

## [1.5.0] - 2026-12-14

### Added
- Tap an IP address or host name in any tool's output (or in a saved history entry) to act on it.
  - An IP address: copy it, ping or traceroute it, check its ports, look up its reverse DNS (PTR) or its Whois. Ping, Traceroute and Port check use the address's own IP version and start right away.
  - A host name: copy it; ping, traceroute or port-check it with IPv4 and IPv6 buttons (or tap the row for your default); look up its A or AAAA records; send it an HTTPS request; or look up the Whois of its registered domain (www.example.co.uk → example.co.uk).

## [1.4.0] - 2026-12-04

### Changed
- Ping: new sounds for replies (a soft, high pluck) and timeouts (two lower, buzzier falling notes) instead of the system beeps. "Sound on reply" and "Sound on timeout" in Options turn each on or off, and are remembered. When Ping falls back to the system ping, only replies make a sound.

## [1.3.0] - 2026-12-04

### Changed
- Tools remember your last choices: the IP version you pick in Ping, Traceroute, HTTP or Port check, and the resolver and record type you pick in DNS, are what those tools start with next time. They are saved as the defaults in Settings, which you can still change there.

## [1.2.0] - 2026-12-03

### Changed
- Plainer look: tool icons are plain and one color instead of sitting on colored tiles; home shows each tool as an icon and name, all the same size, without taglines; section headings are sentence case instead of all caps; the Running/Done badge next to the screen title is gone (the Run/Stop button already shows it).
- Output lines no longer carry ✓ / ! / ✕ markers or a closing "done" line; warnings and errors are colored, and TalkBack still announces them. Ping's "no replies" and traceroute's "destination unreachable" are now warning lines.
- Settings: shorter About text; "Defaults for new tool screens" is now "Defaults".

## [1.1.0] - 2026-12-03

### Added
- DNS over HTTPS (RFC 8484): pick the Cloudflare, Google, Quad9 or AdGuard DoH preset, or enter any https:// DoH URL as a custom resolver (also as the default in Settings).

### Changed
- DNS shows a short answer by default, like `dig +short`: just the record data, or one line saying NXDOMAIN or NODATA. Turn off Short answer in Options for the full dig-style output.
- Options is now a small row under the Run button in every tool.

## [1.0.1] - 2026-12-03

### Fixed
- Every tool failed with NetworkOnMainThreadException: runs now always happen on a background thread. A unit test now fails if a tool ever runs on the main thread again.

### Added
- DNS resolver presets: Cloudflare, Google, Quad9 and AdGuard, each with IPv4 and IPv6 addresses, plus this network's server or a custom address. Available in the DNS tool and as the default in Settings.

## [1.0.0] - 2026-12-03

First public release.

### Added
- Light theme by default, with a Theme setting (Light, Dark, System) and optional wallpaper colors on Android 12+.
- Summary strip above the output with the headline numbers for each tool: packets received, average and loss for Ping; hops for Traceroute; status, answer count and time for DNS; status, total time and size for HTTP; open, closed and filtered counts for Port check.
- Find in output with match count and previous/next, plus a Wrap long lines toggle.
- Recent targets: one tap refills a tool's input; the home screen lists the last three runs.
- History detail with Run again and Edit inputs; swipe to delete with Undo; confirmation before Clear all.
- Whois uses RDAP for domains (via IANA's bootstrap file) and shows registrar, dates, status, name servers and DNSSEC.
- DNS: dig-style output (header, flags, sections), TCP option, and HTTPS, DS and DNSKEY record types.
- HTTP: redirect chain, the request headers actually sent, certificate validity with days left, SANs and SHA-256 fingerprint.
- Network info: validation, captive-portal and metered status, gateway, Private DNS, MTU, routes and address scopes.

### Fixed
- Traceroute shows intermediate routers (it uses the system `ping` per hop; an unprivileged ICMP socket can't receive the TTL-exceeded replies).
- Ping no longer crashes on Android 8 and 9.
- Plain `http://` URLs work.
- Large HTTP responses are streamed and capped at 256 KB instead of crashing the app.
- DNS queries go straight to the chosen server and are never answered from a cache; with no resolver set, the network's own DNS server is used.
- Whois follows registrar and rwhois referrals.
- Stop ends a run immediately, and a new run can't overlap the previous one.
- Settings defaults apply to tool screens, and typing in settings is smooth.
- Tool screens scroll as one page, so Run is reachable with the keyboard open; no doubled system-bar padding.
- Output survives rotation and process death; numbers are formatted the same in every locale.

### Changed
- Removed the location, notification and Wi-Fi permissions. The app needs only Internet and network state.
- Port check scans 32 ports at a time.
- All screen text is in string resources, ready for translation.
- TalkBack: status glyphs on output lines are read aloud, swipe-to-delete has a Delete action, and section titles are headings.
- Faster first launch: the AndroidX Baseline Profiles are installed at startup, and an app-specific profile can be generated with `./gradlew :app:generateBaselineProfile`.

[Unreleased]: ../../compare/v1.6.1...HEAD
[1.6.1]: ../../compare/v1.6.0...v1.6.1
[1.6.0]: ../../compare/v1.5.0...v1.6.0
[1.5.0]: ../../compare/v1.4.0...v1.5.0
[1.4.0]: ../../compare/v1.3.0...v1.4.0
[1.3.0]: ../../compare/v1.2.0...v1.3.0
[1.2.0]: ../../compare/v1.1.0...v1.2.0
[1.1.0]: ../../compare/v1.0.1...v1.1.0
[1.0.1]: ../../compare/v1.0.0...v1.0.1
[1.0.0]: ../../releases/tag/v1.0.0
