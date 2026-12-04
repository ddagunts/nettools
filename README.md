# NetTools

A network troubleshooting toolkit for Android: ping, traceroute, DNS, whois, HTTP, port check, public IP and network info, with readable output you can search, copy and share.

No ads, no analytics, no tracking. The app asks for two permissions: Internet and network state.

<p>
  <img src="docs/screenshots/01-home-light.png" width="240" alt="Home screen with eight tools">
  <img src="docs/screenshots/02-ping-light.png" width="240" alt="Ping results with summary strip">
  <img src="docs/screenshots/13-ping-dark.png" width="240" alt="Ping in dark theme">
</p>

## Tools

| Tool | What it shows |
|---|---|
| **Ping** | Reply times, loss, min/avg/max/mdev. Uses an unprivileged ICMP socket, or the system `ping` where that's blocked. Optional beep on reply or timeout. |
| **Traceroute** | Every hop with its address, optional reverse-DNS name and approximate time (marked `~`), up to 64 hops, IPv4 or IPv6. |
| **DNS** | Any common record type (A, AAAA, CNAME, MX, TXT, NS, SOA, PTR, SRV, CAA, HTTPS, DS, DNSKEY), asked directly of the network's DNS server, a public resolver (Cloudflare, Google, Quad9, AdGuard; IPv4, IPv6 or DNS over HTTPS) or any server or DoH URL you enter, over UDP, TCP or HTTPS. Short answers like `dig +short` by default, full `dig`-style output on request. |
| **Whois** | RDAP for domains (registrar, dates, status, name servers, DNSSEC), classic whois with referrals for IPs and ASNs, plus origin AS. |
| **HTTP** | Any method, custom headers and body; redirect chain, timings, response headers, TLS version, cipher and certificate details. Bodies are capped at 256 KB. |
| **Port check** | TCP connect to up to 1024 ports, 32 at a time: open, closed or filtered. |
| **My IP** | Your public IPv4 and IPv6 addresses. |
| **Network info** | Active network, validation, metered and captive-portal status, addresses and their scope, gateway, DNS, Private DNS, MTU, routes, and every interface. |

Every run is saved to History with its full output, so you can reopen it, run it again, or edit its inputs. Star a tool's inputs to keep them in Favorites.

## Install

Download the latest `NetTools-vX.Y.Z.apk` from [Releases](../../releases) and open it on your phone. Android 8.0 or newer is required. You'll need to allow installing apps from your browser or file manager.

Updates install over the previous version as long as both come from these releases.

### Verify a download

Every release is signed with the same key. Its certificate SHA-256 fingerprint is:

```
5d4b9167247fe45ee7c4f53ee94db633ffb155b357d24f04a8489bc4c2873187
```

Each release also lists the APK's SHA-256 checksum.

```sh
sha256sum -c NetTools-vX.Y.Z.apk.sha256
apksigner verify --print-certs NetTools-vX.Y.Z.apk   # "SHA-256 digest" must match the fingerprint above
gh attestation verify NetTools-vX.Y.Z.apk -R ddagunts/nettools   # proves it was built by this repo's workflow
```

## Privacy

NetTools contacts only the hosts you enter, plus:

- **icanhazip.com**, when you run My IP;
- **data.iana.org** (RDAP directory, cached for a day) and the registry's RDAP or whois servers, when you run Whois;
- **whois.cymru.com**, for the origin AS of an IP in Whois.

History, favorites and settings stay on the device. They are included in Android's device backup.

## Build

Requirements: JDK 21 and the Android SDK (platform 37.1).

```sh
./gradlew :app:assembleDebug          # app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:testDebugUnitTest      # unit tests (JVM + Robolectric)
./gradlew :app:lintDebug              # Android Lint, fails on errors
```

`testDebugUnitTest` also renders the main screens in light and dark to `app/build/outputs/screenshots/` (Robolectric native graphics), which is where `docs/screenshots/` comes from.

Emulator tests run on a Gradle Managed Device (needs KVM; downloads a system image the first time):

```sh
GPU=-Pandroid.testoptions.manageddevices.emulator.gpu=swiftshader_indirect
./gradlew :app:pixel6Api34DebugAndroidTest $GPU                   # screen tour, accessibility checks, screenshots
./gradlew :baselineprofile:pixel6Api34BenchmarkReleaseAndroidTest $GPU   # release-build smoke test and startup benchmark
./gradlew :app:generateBaselineProfile $GPU                       # regenerate the Baseline Profile
```

Releases are signed and published by CI; see [RELEASING.md](RELEASING.md).

### Project layout

```
app/src/main/java/com/dima/nettools/
  core/        Tool registry, ToolViewModel (run/stop/history), networking helpers
  tools/<x>/   One package per tool: Engine (pure logic), ViewModel, Screen
  history/     Room database: history and favorites
  settings/    DataStore preferences
  ui/          Navigation, theme, shared components, list screens
baselineprofile/  Baseline Profile generator and release-build macrobenchmarks
```

## License

Apache License 2.0. See [LICENSE](LICENSE).
