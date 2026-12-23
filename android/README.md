# TailRemote Community for Android

Independent experimental Android viewer for Lewis Orton’s [TailRemote](https://github.com/LewisOrton/tailremote). This community client is independent of the official native app.

## Use

Install the test APK on Android 8 or later. Use a desktop running TailRemote with the v2.4 binary input protocol. For Tailscale, connect Android to your tailnet first and enter the exact HTTPS URL from your host. A bare name defaults to HTTPS port 7443. For Direct Mode enter the full HTTP URL and port on a trusted private LAN or encrypted VPN. HTTP exposes signaling and credentials. Never expose the direct service publicly.

Import a saved QR screenshot or type an address. Verify it before connecting. The QR reader discards query credentials. Enter any required token separately. The viewer keeps its session cookie in memory. Recent successful addresses stay on device. Long-press an entry to forget it.

Tap to click, hold to right-click, drag to select, and use two fingers to scroll. Tap the three dots to reveal controls. Keys sends a block of text. Back, Disconnect and leaving the foreground end a session. The browser option launches the official host viewer in your browser.

## Rebuild on Linux

Use JDK 21, Android platform 36, Android Build Tools 36.0.0, bash, curl, unzip, zip, sha256sum and Node.js 18+. Set JAVA_HOME and ANDROID_HOME. Set STOREPASS to your own private password of at least 12 characters in the environment. Optionally set KEYSTORE to an absolute path. Keep it outside the project. The script creates a new test signing key if missing. A separately signed APK cannot replace this test APK in place.

Run bash build.sh, then bash tests/check.sh. Output is in out/. The test runner fetches the input encoder from the referenced upstream revision, produces JavaScript packet vectors and compares them with Java. The HTTP test server binds only to loopback. No desktop or account is used by these tests.

## Scope

Native Java Activity, org.webrtc SurfaceViewRenderer and default decoder factory, H.264 receive-only offer and optional audio. No STUN or TURN service configured. The offer requests an embedded cursor. Hardware decoder availability and host support govern playback. No guaranteed latency, battery performance or maximum frame rate. No HEVC, clipboard sync, file transfer, automatic reconnection, live camera scanning, Wake-on-LAN or gamepad support in this alpha.

## Credits and licensing

Community viewer source is distributed under GNU AGPL v3. See LICENSE. Interoperability references include TailRemote web/session.js, web/input-sender.js, web/api.js and web/style.css. The upstream code and project belong to their respective authors. The JavaScript test reference is downloaded separately.

Native WebRTC binary dependency from https://github.com/webrtc-sdk/android version 144.7559.14, WebRTC project https://webrtc.googlesource.com/src/ under BSD-style terms and component licenses. QR decoding by ZXing core 3.5.3 https://github.com/zxing/zxing under Apache License 2.0. JVM test dependency org.json 20250517. Versions and SHA-256 values are pinned in build and test scripts.

## Android verification

The verification workflow runs when the Android code or workflow changes on android-dev. Fork owners must enable GitHub Actions first. The runner builds with a temporary key, runs protocol checks and launches the new build in a disposable emulator. It does not publish an APK. The workflow does not skip failures or suppress failure statuses.

From android/ use Python 3.12 in an isolated virtual environment and install tests/requirements.txt. Run python tests/live.py to exercise the loopback HTTP and WebRTC fixture with two Python peers. The generated video alternates between solid colors and the sound is a low-volume tone. peer-results.txt records the five local fixture checks. They do not verify Android playback.

Run python tests/smoke.py only on a single clean, dedicated English Android emulator with adb on PATH and a freshly built test APK. It changes emulator animation settings, signs in with dummy data, requires actual changes in rendered pixels, checks a return tap and verifies session cleanup. Host loopback uses the emulator alias 10.0.2.2. This checks a synthetic stream and does not certify speaker output or official desktop compatibility. Android results are pending. No real desktop, passwords or keys are included.
