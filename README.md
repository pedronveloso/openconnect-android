# PNV Tunnel for Android

A personal fork of [ics-openconnect](https://gitlab.com/openconnect/ics-openconnect),
an Android VPN client built on [OpenConnect](https://www.infradead.org/openconnect/).
It is not an official release, and is not published in any app store.

[Website](https://tunnel.pnvdigital.com/) · [Privacy Policy](https://tunnel.pnvdigital.com/privacy/)

| Connected | Apps Tunneling | Profile |
|---|---|---|
| <img src="docs/screenshots/home.png" width="240" alt="Home screen while connected"> | <img src="docs/screenshots/split-tunnel.png" width="240" alt="Apps Tunneling screen"> | <img src="docs/screenshots/profile.png" width="240" alt="Profile editor"> |

## Features

- Cisco AnyConnect / OpenConnect, Juniper Network Connect, Palo Alto
  GlobalProtect, Pulse Connect Secure, F5 BIG-IP, Fortinet and Array SSL VPNs.
  This fork is only used with Cisco servers.
- Apps Tunneling (split tunneling per app): chosen apps go around the VPN, or only chosen apps use
  it. The list can be changed while connected, without logging in again.
- Direct websites (Android 13+): listed sites bypass the VPN while the rest of a
  browser's traffic uses it. New profiles start with a list of sites that were seen going
  direct. Site management, a screen of its own, lists them. Each site has a switch and a test that shows which way it went, and a site that
  went through the VPN can have its address added from the same row. Sites are turned into
  addresses when the VPN connects, so a site that moves, or a browser with its own secure
  DNS, can still go through the VPN. Edits reach a running connection at once.
- Tracker blocking, off until switched on: while connected, DNS lookups of the trackers on
  DuckDuckGo's app tracker list are answered locally. It counts them per app, lets you allow
  or block domains, and updates the list only when asked. It does not remove ads served from
  the same domain as the content, and browsers with their own secure DNS get past it.
- Server lists: built in, or imported, with a server chosen per profile.
- Login on the home screen, which password managers can fill.
- Client certificates, TOTP software tokens and batch mode.
- A status notification with a Disconnect button, and a Quick Settings tile.
- No root needed.

## Requirements

Android 12 or later on an `arm64-v8a` device, and an account on a VPN server.

## Building

You need Docker, JDK 21 and the Android SDK (platform 37.1 and NDK r30).

The native libraries and their Java wrappers are not in git. Build them once after
cloning, and again after changing anything in `external/`:

```sh
git submodule update --init
./misc/build-native-docker.sh
```

This runs an emulated x86-64 container and takes a long time. Then build the app:

```sh
export JAVA_HOME=/path/to/jdk-21
export ANDROID_HOME=/path/to/android-sdk
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

For a signed release build, create `app/release.properties` (ignored by git) with
the keys `path`, `alias` and `password`, then run `./gradlew assembleRelease`.
Updates to PNV Tunnel require the same application ID and signing key.

Android installs PNV Tunnel (`com.pnvdigital.tunnel`) alongside the older
OpenConnect app (`net.openconnect_vpn.android`). The older app keeps its profiles
and settings. Create or configure your profiles in PNV Tunnel and grant it VPN
permission when you first connect.

## Testing

GitHub Actions runs the native traffic parser test, Android and Compose lint,
JVM tests, and a debug build on pull requests and pushes to `main`.
Lint warnings fail CI.

Dependabot opens update pull requests for Gradle and GitHub Actions once a month.
The native library versions in `external/Makefile` are updated by hand.

Set the `OPENCODE_API_KEY` repository secret to enable advisory OpenCode
comments on ready pull requests from trusted branches in this repository. The
review sends the PR diff and relevant source context to OpenCode's model
provider.

```sh
make -C external test
./gradlew testDebugUnitTest lint
./gradlew connectedDebugAndroidTest
```

Run the second one on an emulator only: it uninstalls the app, which deletes its
profiles.

For a server to connect to, `misc/test-server/run.sh` starts a throwaway `ocserv`
in Docker. From the emulator its address is `10.0.2.2:4443`, with login `tester`
and password `test-pass`. `misc/test-server/run.sh stop` removes it.

The live VPN traffic tests need the test server and a disposable emulator
started with `-read-only`. Use the emulator serial shown by `adb devices`.

```sh
./misc/test-server/test-traffic.sh emulator-5580
```

These tests exercise login retries, session resets, and applying a split-tunnel
change while traffic is being counted.

## Backups

Profiles can hold passwords and token secrets, so they are left out of cloud
backups. A direct transfer to a new phone includes them.

## Credits and license

Based on [ics-openconnect](https://gitlab.com/openconnect/ics-openconnect) by
Kevin Cernekee and contributors. Much of its Java code was derived from
[OpenVPN for Android](https://github.com/schwabe/ics-openvpn) by Arne Schwabe.
The fork is maintained by [Pedro Veloso](https://pedronveloso.com/).

Licensed under GPLv2 or later, with an OpenSSL linking exception. See
[COPYING](COPYING) and [misc/doc/LICENSE.txt](misc/doc/LICENSE.txt). The bundled
libraries have their own licenses, listed in the app's About screen.
