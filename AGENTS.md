# AGENTS.md

A personal fork of [ics-openconnect](https://gitlab.com/openconnect/ics-openconnect),
an Android client for Cisco AnyConnect / OpenConnect VPNs. It runs on the
owner's phone only.

## Git

- Sign off commits (`git commit -s`). Use
  [pedronveloso/openconnect-android](https://github.com/pedronveloso/openconnect-android)
  for pushes and pull requests requested by the owner.
- `.gitlab-ci.yml` and `metadata/` are upstream's and still name older versions.
  This file and `README.md` are current for the fork.

## Versioning

The app follows [semantic versioning](https://semver.org). Every change a user
can notice bumps the version in `app/build.gradle`, in the same pull request:

- MAJOR: something the user relies on is removed or stops being compatible, such
  as profiles that have to be set up again.
- MINOR: a new feature or a noticeable change in behaviour.
- PATCH: a bug fix, including a visible fix that comes with a dependency update.

Refactoring, tests, CI and documentation leave the version alone. A pull request
with several changes takes one bump, the largest that applies.

`versionName` is `MAJOR.MINOR.PATCH`, and `versionCode` is
`MAJOR * 10000 + MINOR * 100 + PATCH` (1.13.0 is 11300).

## Layout

- `app/`: the Android app. The service and core are Java; the UI is Jetpack
  Compose in Kotlin. There are no XML layouts or preference screens.
- `external/`: the native build (OpenConnect and stoken are submodules).
- `misc/`: the Docker build for the native libraries.

Under `app/src/main/java/net/openconnect_vpn/android/`:

- `core/OpenVpnService.java`: the VPN service and its notifications.
- `core/OpenConnectManagementThread.java`: the session, the tun device and the
  per-app filter.
- `ui/`: Compose screens (`XScreen` is stateless with previews, `XRoute` wires
  it up); `data/`: what they read from the service and the profiles.
- `ui/AppNavigation.kt` holds the screens of `MainActivity`, the only screen
  activity: home, profile editor, split tunnel, log, settings and about. The log screen is the
  [in-app log viewer](https://github.com/pedronveloso/Android-PNV-In-App-Logs-Viewer). Chinese
  apps are recognised by the list in `data/ChineseApps.kt`.
- `logging/`: log with Timber, never `android.util.Log`. `AppLog` plants logcat and
  the capture the log screen reads, which persists across crashes and redacts before
  storing; `SessionLog` turns the VPN session's lines into Timber calls.
- `data/ProfileSettings.kt`: the preference keys of a profile and their defaults.
  A new profile must have them stored, as the connection reads a missing switch
  as off.
- `data/trackers/`: tracker blocking. `external/tunnel-traffic.patch` hands the DNS
  packets of the tunnel to `TrackerBlocker`; the list and its rules are in
  `app/src/main/assets/trackers/` (see the `NOTICE.md` there for their licences).
- `ui/about/Disclosures.kt` credits the libraries; keep it in step with
  `external/Makefile`.

## Build

minSdk 31, target and compile SDK 37, `arm64-v8a` only, NDK r30, JDK 21.
On macOS:

```sh
export JAVA_HOME=$(brew --prefix openjdk@21)/libexec/openjdk.jdk/Contents/Home
export ANDROID_HOME=$HOME/Library/Android/sdk
./gradlew assembleRelease lint
```

The native libraries and wrapper jars are not in git. After a fresh clone, or
after changing `external/`, build them before running Gradle:

```sh
git submodule update --init
./misc/build-native-docker.sh
```

This takes a long time, because it runs an emulated x86-64 container.

- `external/Makefile` overrides the library versions that upstream OpenConnect
  pins. New versions need their SHA-256 updated there too.
- nettle stays on 3.x, because stoken does not compile against nettle 4.

## Signing and installing

Release builds are signed using `app/release.properties` (git-ignored; keys
`path`, `alias`, `password`). Never print or commit it. The same key has to be
used to install over the app on the phone without losing its profiles.

```sh
adb install -r app/build/outputs/apk/release/app-release.apk
```

Installing disconnects a running VPN session, so ask first. Don't uninstall the
app from the phone without asking: that deletes its profiles.

## Testing

`./gradlew testDebugUnitTest` covers the UI state logic, and
`./gradlew connectedDebugAndroidTest` the Compose screens. Use an emulator for the
latter: it uninstalls the app, which deletes its profiles. Run `lint`, then check behaviour on an
emulator (start it with `-read-only`) against a temporary `ocserv` server in
Docker (`misc/test-server/run.sh`), reachable from the emulator at `10.0.2.2`. Only a test on the phone
shows how the real Cisco server behaves.

## Behaviour to preserve

- Tracker blocking fetches nothing by itself: the list is updated only from the
  button, and the bundled one works offline. Names under the VPN's search domain
  are never blocked.
- The login form keeps its fields while the app is in the background. Password
  managers fill the fields they saw before opening their own window.

- Changing the per-app list while connected pauses the OpenConnect mainloop,
  establishes a new tun device, hands it to the library and only then closes the
  old one. The session resumes without a new login.
- When only selected apps use the VPN, this app stays in the tunnel (KeepAlive
  needs it), and an empty list is refused because it would route everything.
