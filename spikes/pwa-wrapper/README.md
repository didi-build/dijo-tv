# PWA → Google TV wrapper (spike)

Standalone spike, not part of the launcher build. See [docs/spikes/005-pwa-tv-wrapper.md](../../docs/spikes/005-pwa-tv-wrapper.md).

```
python3 prepare.py <url> [--name NAME] [--package ID] [--icon FILE] [--no-adblock] [--version-code N]
ANDROID_HOME=<sdk> ../../gradlew -p . assembleRelease
node test/tvnav.test.js
```

The APK lands in `build/outputs/apk/release/`. Keep `--package` the same across builds of one PWA so a new build installs as an update.
