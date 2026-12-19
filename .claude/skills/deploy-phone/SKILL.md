---
name: deploy-phone
description: Build the signed release APK, lint it, install it on the physical phone after confirmation, and keep the phone awake with KeepAlive
disable-model-invocation: true
---

# Deploy to the phone

Never print or commit `app/release.properties`. Never uninstall the app: that deletes the profiles.

1. Check `adb devices`. Use the physical phone, not an emulator. If none is listed, or several are, stop and ask.
2. Build and lint:
   ```sh
   export JAVA_HOME=$(brew --prefix openjdk@21)/libexec/openjdk.jdk/Contents/Home
   export ANDROID_HOME=$HOME/Library/Android/sdk
   ./gradlew assembleRelease lint
   ```
   If the build or lint fails, report the errors and stop. If the native libraries are missing, tell the user to run `./misc/build-native-docker.sh` (slow). Don't run it unasked.
3. Ask before installing, in a paragraph of its own: installing disconnects a running VPN session. Check first whether the VPN is up, if that's visible, and say so.
4. After approval, run `adb -s <serial> install -r app/build/outputs/apk/release/app-release.apk`. Always use `-r`.
   If it fails with a signature mismatch, stop and report it. Don't uninstall.
5. Start KeepAlive so the phone stays awake: `adb -s <serial> shell am start -n ai.desertant.keepalive/.MainActivity`.
   If it isn't installed, say so. Source: `~/dev/desertant/tools/da-keep-phone-alive`.
6. Report the outcome plainly: built, installed, or what failed.
