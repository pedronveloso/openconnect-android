---
name: emulator-test
description: Run unit tests, lint, and Compose instrumentation tests on a read-only emulator, optionally against the throwaway ocserv test server
disable-model-invocation: true
---

# Emulator test

`connectedDebugAndroidTest` uninstalls the app, which deletes its profiles. Run it only on an emulator, never on the phone.

1. Run `adb devices`. If a physical phone is attached, always pass `-s <emulator-serial>` and set `ANDROID_SERIAL` to the emulator for Gradle. Never target the phone.
2. Set up the environment:
   ```sh
   export JAVA_HOME=$(brew --prefix openjdk@21)/libexec/openjdk.jdk/Contents/Home
   export ANDROID_HOME=$HOME/Library/Android/sdk
   ```
3. Run `./gradlew testDebugUnitTest lint`. Report failures and stop if they fail.
4. If no emulator is running, start one in the background with `-read-only`, for example `$ANDROID_HOME/emulator/emulator -avd Pixel_8 -read-only`. List AVDs with `emulator -list-avds`. Wait for `adb shell getprop sys.boot_completed` to return 1. Only stop an emulator you started, by its process id.
5. Run `ANDROID_SERIAL=<emulator-serial> ./gradlew connectedDebugAndroidTest`.
6. If the user asked for a behaviour check (login, split tunnel, per-app changes), start the server with `./misc/test-server/run.sh`. It listens on 4443 and the emulator reaches it at `10.0.2.2:4443`. The login is `tester` / `test-pass`, and the certificate is self-signed. Drive the app and verify. Afterwards run `./misc/test-server/run.sh stop`.
7. Report what passed and failed. Real Cisco server behaviour can only be checked on the phone, so say so when relevant.
