# Egg Timer for Android

[![Android CI](https://github.com/sumoward/egg-timer-android/actions/workflows/android.yml/badge.svg)](https://github.com/sumoward/egg-timer-android/actions/workflows/android.yml)
[![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack_Compose-7F52FF.svg)](app/build.gradle.kts)

A Kotlin and Jetpack Compose timer for large, fridge-cold eggs. Lower the eggs into already-boiling water, start the timer as they go in, and keep a gentle boil.

| Doneness | Cook time |
| --- | --- |
| Soft | 6 minutes |
| Medium | 8 minutes |
| Hard | 11 minutes |

When cooking finishes, transfer the eggs to ice water and tap **Start 2-min ice bath**. Only one timer can run at a time. The alarm repeats at the end of each phase until you stop it or advance to the ice bath. Stopping the bell leaves the completion message visible until you move on.

Use **Pause timer** or **Resume timer** in the app or its notification during either phase. Pausing freezes the countdown, not the cooking or cooling, and the remaining time is kept across restarts.

Allow notifications when the app asks so you can see the timer and stop the alarm from the notification shade. The timer runs in the background and uses Android's alarm volume. If full-screen alerts are allowed in Android settings, completion can wake the display; otherwise use the alarm notification or open the app.

Timers ignore clock adjustments while Android stays on. After a restart, the app restores the countdown or rings for an elapsed timer once Android finishes booting and the device is first unlocked. If you force-stop the app, reopen it to restore the saved timer.

## Known limitations

Sustained alarm sound has not been confirmed on a physical device. On Android emulators, the alarm can go quiet before you tap **Stop alarm**. The stock Android Clock timer showed the same behavior on the same emulators, so we treat this as an emulator audio artifact.

## Build and install

Requires JDK 17, Android SDK Platform 36, and SDK Build Tools 35.0.0. Set `ANDROID_HOME` to your SDK installation or open the project in Android Studio.

```sh
./gradlew --init-script .github/maven-central-mirror.init.gradle testDebugUnitTest assembleDebug lint
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

You can also copy `app-debug.apk` to an Android device running Android 8.0 (API 26) or later and open it. If Android prompts you, allow that file-opening app to install unknown apps.

### Try the alarm without waiting

In the debug APK only, use ADB to set both **new** countdowns to 5 seconds. Then tap **Start cooking** and, after it finishes, **Start 2-min ice bath** as usual. An already-running timer is not changed.

```sh
adb shell am start --activity-single-top -n com.sumoward.eggtimer/.MainActivity --ei debug_timer_seconds 5
```

To restore normal timings for new countdowns:

```sh
adb shell am start --activity-single-top -n com.sumoward.eggtimer/.MainActivity --ei debug_timer_seconds 0
```

The three-note bell comes from [Egg Timer for Chrome](https://github.com/sumoward/egg-timer-chrome), under the [MIT license](app/src/main/assets/chrome-alarm-license.txt).

## Documentation

- [Wiki](https://github.com/sumoward/egg-timer-android/wiki) — project notes and AI lessons learned.
- [Contributing](CONTRIBUTING.md)
- [Security](SECURITY.md)
- [Code of Conduct](CODE_OF_CONDUCT.md)
- Licence: MIT — see [`LICENSE`](LICENSE).
