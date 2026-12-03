# NetTools — Android Network Toolbox for Sysadmins

An open-source Android app bundling the diagnostic tools a sysadmin reaches for when a network is misbehaving: ping, traceroute, DNS, whois, HTTP, and related utilities. IPv4/IPv6 selectable per request.

---

## Goals & Non-Goals

**Goals**
- Give a sysadmin the core Unix network toolkit on a phone, with readable output and shareable results.
- No root required. No proprietary SDKs. Works offline for any target reachable on the current network.
- IPv4 / IPv6 / auto selection is a first-class switch on every tool that resolves names.
- Fast, keyboardable, scriptable-feeling — history, favorites, copy/share, and a "run again" affordance.

**Non-Goals (v1)**
- No packet capture (`tcpdump`) — requires VPNService tricks or root; defer.
- No ARP/LAN scanner — defer to v2.
- No SSH/Telnet client — separate concern.
- No Wake-on-LAN — easy later but not the target use case.

---

## Tools to Ship (v1)

| # | Tool | Backbone | Notes |
|---|---|---|---|
| 1 | **Ping** | Unprivileged ICMP datagram socket (`IPPROTO_ICMP` / `IPPROTO_ICMPV6`), fall back to `/system/bin/ping[6]` | Continuous stats: min/avg/max/mdev, loss %, per-packet RTT |
| 2 | **Traceroute** | UDP probes with incrementing TTL, listen on an ICMP socket for TIME_EXCEEDED | Per-hop RTT × 3, resolve PTR for each hop (optional), IPv4 and IPv6 |
| 3 | **DNS lookup** | `dnsjava` library (pure Java, IPv6-capable) | Record types: A, AAAA, CNAME, MX, TXT, NS, SOA, PTR, SRV, CAA, ANY. Custom resolver (e.g. 1.1.1.1, 8.8.8.8, system). DoT/DoH optional |
| 4 | **Reverse DNS** | `dnsjava` PTR | Accept IPv4 or IPv6 literal |
| 5 | **Whois** | Raw TCP to port 43 | Referral following (IANA → RIR → registrar); ASN whois via `whois.cymru.com` for IPs |
| 6 | **HTTP client** | OkHttp with a custom `Dns` that filters by family | Method, headers, body, follow-redirects toggle, TLS info, HTTP/2 + HTTP/3 (OkHttp supports H2; H3 via Cronet optional), timing breakdown (DNS / connect / TLS / TTFB / download) |
| 7 | **Port check** | TCP `connect()` with timeout; UDP probe optional | Single port and small ranges; not a scanner |
| 8 | **My IP** | HTTPS to `ipv4.icanhazip.com` / `ipv6.icanhazip.com` (user-configurable endpoints) | Shows both families side-by-side |
| 9 | **Network info** | `ConnectivityManager` + `NetworkInterface` | Active link, SSID/BSSID (with location perm), all interfaces with v4/v6 addresses, MTU, default gateway, DNS servers |

### Stretch (gate behind v1.1)
- mtr-style continuous traceroute
- HTTP header-only (`HEAD`) with cert chain inspector
- SSL/TLS probe (`openssl s_client`-lite): cert chain, expiry, SANs, cipher, ALPN
- MTU path discovery (DF bit via raw ICMP — may need fallback)

---

## IPv4 / IPv6 Selection

A single `AddressFamily { Auto, V4, V6 }` enum threaded through every tool. Implementation surface:

- **Resolver level:** `dnsjava` asked for A vs AAAA vs both; pick the first matching the selected family.
- **OkHttp:** custom `Dns` implementation that filters `InetAddress.getAllByName` results by `Inet4Address` / `Inet6Address`.
- **Sockets:** `Socket`/`DatagramSocket` bound to the chosen address; for ping, pick `IPPROTO_ICMP` vs `IPPROTO_ICMPV6` based on the target.
- **UI:** a three-way segmented control at the top of every screen that needs it. Persisted per tool.

---

## Technical Decisions

| Decision | Choice | Why |
|---|---|---|
| Language | **Kotlin** | Modern Android standard |
| UI | **Jetpack Compose + Material 3** | Less boilerplate, theming, easier to iterate |
| Min SDK | **API 26 (Android 8)** | Unprivileged ICMP datagrams available; covers >95 % of devices; matches ScreenCast project choice |
| Target SDK | **API 34 (Android 14)** | Current Play / F-Droid expectation |
| Arch | **MVVM, ViewModel + StateFlow**, repositories per tool | Each tool is a self-contained module |
| Async | **Kotlin coroutines + Flow** | Tools emit lines/events as they run; Flow maps cleanly |
| DI | **Hilt** (or manual if Hilt feels heavy for this size) | Swap resolvers, HTTP clients in tests |
| Persistence | **Room** for history/favorites | SQLite-backed, coroutine-friendly |
| License | **Apache 2.0** | Permissive; consistent with ScreenCast |
| Distribution | **F-Droid + GitHub Releases APK** | No proprietary deps → F-Droid-clean |

---

## Libraries (all OSS, F-Droid-friendly)

| Library | Purpose | License |
|---|---|---|
| `dnsjava:dnsjava` | DNS resolver with full record-type support | BSD-2 |
| `com.squareup.okhttp3:okhttp` | HTTP/1.1 + HTTP/2 client | Apache-2.0 |
| `androidx.compose.*`, `material3` | UI | Apache-2.0 |
| `androidx.room:*` | History / favorites DB | Apache-2.0 |
| `androidx.datastore:preferences` | Settings | Apache-2.0 |
| `org.jetbrains.kotlinx:kotlinx-coroutines-android` | Concurrency | Apache-2.0 |
| `com.jakewharton.timber:timber` | Logging | Apache-2.0 |

No Google Play Services. No Firebase. No analytics.

---

## Project Structure (proposed)

```
Tools/
├── app/
│   └── src/main/java/com/dima/nettools/
│       ├── core/
│       │   ├── AddressFamily.kt
│       │   ├── net/
│       │   │   ├── Resolver.kt           # dnsjava wrapper, family-filtered
│       │   │   ├── IcmpSocket.kt         # unprivileged ICMP helpers
│       │   │   └── PortProbe.kt
│       │   └── result/
│       │       ├── LineEvent.kt          # streaming tool output model
│       │       └── ToolResult.kt
│       ├── tools/
│       │   ├── ping/
│       │   │   ├── PingEngine.kt         # socket + binary fallback
│       │   │   ├── PingViewModel.kt
│       │   │   └── PingScreen.kt
│       │   ├── traceroute/
│       │   │   ├── TracerouteEngine.kt
│       │   │   ├── TracerouteViewModel.kt
│       │   │   └── TracerouteScreen.kt
│       │   ├── dns/
│       │   │   ├── DnsEngine.kt
│       │   │   ├── DnsViewModel.kt
│       │   │   └── DnsScreen.kt
│       │   ├── whois/
│       │   │   ├── WhoisEngine.kt        # TCP :43 with referral follow
│       │   │   ├── WhoisViewModel.kt
│       │   │   └── WhoisScreen.kt
│       │   ├── http/
│       │   │   ├── HttpEngine.kt         # OkHttp + family-filtered Dns
│       │   │   ├── HttpViewModel.kt
│       │   │   └── HttpScreen.kt
│       │   ├── port/
│       │   │   └── …
│       │   └── netinfo/
│       │       └── …
│       ├── history/
│       │   ├── HistoryDao.kt
│       │   ├── HistoryEntity.kt
│       │   └── HistoryRepository.kt
│       ├── ui/
│       │   ├── theme/                    # Material 3 theme, dark/light/dynamic
│       │   ├── common/                   # Segmented control, output pane, run button
│       │   └── MainActivity.kt           # Scaffold + nav
│       └── settings/
│           ├── SettingsScreen.kt
│           └── SettingsStore.kt          # DataStore
├── buildSrc/ or version catalog
├── build.gradle.kts
├── settings.gradle.kts
└── PLAN.md
```

---

## UI / UX Sketch

**Top-level nav:** bottom bar with *Tools*, *History*, *Favorites*, *Settings*. On tablets / landscape, a side rail.

**Tools screen:** grid of cards — Ping, Traceroute, DNS, Whois, HTTP, Port, My IP, Network Info. Tap → tool screen.

**Tool screen shared skeleton:**
1. Target input (with autocomplete from history).
2. Address-family segmented control (`Auto / v4 / v6`) where applicable.
3. Tool-specific options collapsed by default (packet count, timeout, record type, HTTP method, headers, body…).
4. **Run / Stop** button.
5. Scrollable monospaced output pane, streamed line-by-line.
6. Footer actions: Copy, Share, Save to Favorites, Run again.

**Output pane** is the anchor of the experience: a true monospace view with selection, find-in-output, wrap toggle, and auto-scroll pause when the user scrolls up — all the things that make terminal output usable on a phone.

**Settings:**
- Default address family
- Default DNS resolver (system / 1.1.1.1 / 8.8.8.8 / 9.9.9.9 / custom)
- DNS-over-HTTPS / DNS-over-TLS toggle
- Ping packet size / count defaults
- Traceroute max hops / probes per hop
- HTTP: follow redirects, user-agent, timeout
- Theme (system / light / dark / dynamic color on Android 12+)
- Clear history

---

## Permissions

| Permission | Why |
|---|---|
| `INTERNET` | Everything |
| `ACCESS_NETWORK_STATE` | Know which network we're on, v4/v6 capability |
| `ACCESS_WIFI_STATE` | SSID/BSSID in Network Info |
| `ACCESS_FINE_LOCATION` | Required by Android to expose SSID/BSSID — requested only when user opens Network Info and opts in |
| `POST_NOTIFICATIONS` (13+) | Optional: long-running ping / mtr as a foreground notification |

No `READ_PHONE_STATE`, no contacts, no storage beyond app-private.

---

## Implementation Notes Per Tool

### Ping
- Primary: open `SOCK_DGRAM` on `IPPROTO_ICMP` / `IPPROTO_ICMPV6` via JNI or `android.system.Os.socket`. Android permits this since API 21 depending on the device's `net.ipv4.ping_group_range` — but vendor kernels vary, so **always** have a fallback.
- Fallback: spawn `/system/bin/ping` or `/system/bin/ping6` via `ProcessBuilder` and parse the output. Works on every Android device; loses the ability to tune things like "stop after N probes mid-flight," but is reliable.
- Parse or generate stats ourselves: min/avg/max/mdev, loss %, per-packet RTT, TTL.

### Traceroute
- UDP probes to high ephemeral ports starting at some base, TTL = 1..maxHops.
- Raw ICMP listener socket catches `TIME_EXCEEDED`; socket is the same unprivileged ICMP socket as ping.
- Three probes per hop, show per-hop min/avg/max.
- Async PTR lookups per hop (can be toggled off — matches `traceroute -n`).
- Stop when the destination address responds (Port Unreachable), or maxHops reached.
- IPv6: identical pattern with ICMPv6.

### DNS
- `dnsjava` with a `SimpleResolver` pointed at the chosen server.
- Allow picking query type; default A+AAAA.
- Show raw-ish record output (similar to `dig +noall +answer`) plus a parsed table view.
- DoH/DoT: `dnsjava` has `DohResolver` and `DohTlsResolver`-style options; wire behind a settings toggle.

### Whois
- Open TCP to `whois.iana.org:43`, send `<query>\r\n`, read until EOF.
- Parse the `refer:` / `whois:` line from the response, follow once to the RIR/registrar, then maybe once more if the registrar gives another referral. Cap at 3 hops.
- For IP/ASN targets, also offer a one-shot lookup at `whois.cymru.com` ("begin\n verbose\n <ip>\n end\n") — fast way to get ASN + owner.

### HTTP
- OkHttp `Call`.
- `Dns` interface implementation filters out v4 or v6 based on user's family setting.
- Event listener captures timing: `dnsStart/End`, `connectStart/End`, `secureConnectStart/End`, `requestHeadersEnd`, `responseHeadersStart`, `responseBodyEnd`. Convert to a Waterfall view.
- Show TLS: protocol, cipher suite, cert chain (subject, issuer, SANs, not-before/after, SHA-256 fingerprint).
- Pretty-print bodies by Content-Type (JSON, XML, HTML escape); raw hex view for binary.

### Port check
- `Socket()` with `connect(InetSocketAddress, timeoutMs)`. Report `open / closed / filtered (timeout) / refused`.
- Small port ranges allowed (≤ 1024 targets at a time to stay friendly).

### Network info
- Enumerate `NetworkInterface.getNetworkInterfaces()`; show name, MAC (redacted by default on Android 10+ anyway), MTU, v4 addresses, v6 addresses (split into link-local / ULA / global).
- `ConnectivityManager.getActiveNetwork()` + `LinkProperties` for DNS servers, default route, search domains.
- Wi-Fi SSID/BSSID via `WifiManager` (location permission).

---

## History & Favorites

- Every run writes a `HistoryEntity { id, tool, target, options, startedAt, summary, outputCompressed }`.
- `HistoryScreen` lists runs grouped by day; tap a run to re-open it with output intact; "Run again" reuses the exact options.
- Favorites = named queries, e.g. *"ping our gateway"*, *"dig MX example.com"*. Pinnable on the Tools grid.

---

## Testing Strategy

- Unit tests per engine with fake resolvers / fake sockets.
- Instrumented tests that hit real loopback / `localhost` targets.
- A debug-only "offline" mode that stubs all network calls for UI screenshot/record tests.
- Golden output comparisons for parsers (ping stats, whois referral chain).

---

## Milestones

| M | Scope | Rough shape |
|---|---|---|
| **M0 — skeleton** | Empty app: Compose scaffold, bottom nav, Tools grid, theme, settings store, history DB wired but empty. | 1 evening |
| **M1 — DNS + HTTP** | Two tools end-to-end, including family switch and history. Proves the whole stack. | 2–3 evenings |
| **M2 — Ping + Traceroute** | ICMP socket path and binary fallback, traceroute with PTR. | 3–4 evenings |
| **M3 — Whois + Port + My IP + Net Info** | Remaining v1 tools. | 2–3 evenings |
| **M4 — Polish** | Find-in-output, share sheets, favorites, dynamic color, accessibility pass, F-Droid metadata (`fastlane/metadata`), reproducible build check. | 2 evenings |
| **M5 — Release** | GitHub Actions CI (build + unit tests + lint), signed release, F-Droid submission PR. | 1 evening |

---

## Risks & Open Questions

| Risk | Mitigation |
|---|---|
| Unprivileged ICMP disabled on some vendor kernels | Always have the `/system/bin/ping` fallback; detect at startup |
| OkHttp doesn't support HTTP/3 natively | Skip H3 for v1; add Cronet-only build variant later if wanted (Cronet is BSD but big) |
| DoH/DoT adds complexity | Hide behind a settings toggle; default to system resolver |
| Location permission for SSID feels gross to users | Only request when user taps "Show SSID" in Network Info; explain why in-app |
| F-Droid reproducible build | Pin all versions, avoid non-deterministic resource generation, document build env |
| Battery drain from long-running ping | Foreground service + notification if > 30 s; auto-stop by default after 100 packets |

---

## Out of Scope / Future

- Packet capture via VPNService (intercept + pcap-export) — significant work, its own app almost.
- ARP / mDNS LAN scanner.
- iperf3 client.
- SSH/Telnet.
- Wake-on-LAN sender.
- Shortcuts / Quick Settings tile for "Ping gateway now."
- Tasker / intent API for scripted use.
