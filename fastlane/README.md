# Play release preparation

`metadata/android/en-US` holds the English listing draft. For a signing-independent check:

```sh
./gradlew bundleRelease
```

The resulting unsigned bundle is `app/build/outputs/bundle/release/app-release.aab`. Configure the owner's Play upload key before building a signed release bundle. The debug APK is for sideload testing, not for Play.

The planned privacy policy is https://sumoward.github.io/egg-timer-site/privacy.html. Verify it is live, add a policy link or text in the app, and supply it in Play Console. Capture phone screenshots and add the Play icon and feature graphic. Review the foreground service, exact alarm and full-screen intent declarations against the timer behavior and current Play policy; do not assume any permission will be approved.
