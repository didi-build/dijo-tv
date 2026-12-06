# Spike 001 prototypes (throwaway)

Two prototypes of the same launcher screen, used only to decide hybrid vs native. See [the spike plan](../../docs/spikes/001-launcher-performance.md). Delete this folder once the decision is recorded.

- `hybrid/`: prototype H, a Kotlin shell hosting a WebView; the UI is in `hybrid/src/main/assets/web/`.
- `compose/`: prototype N, native Compose for TV.
- `kit/`: shared code for both: the on-screen measurement overlay (`SpikeMetrics`) and the TV app list and card images (`AppRepo`).

Build (JDK 17+, Android SDK with platform 35 and build-tools 35):

```
echo "sdk.dir=/path/to/android-sdk" > local.properties
gradle :hybrid:assembleRelease :compose:assembleRelease
```

Outputs: `hybrid/build/outputs/apk/release/hybrid-release.apk` and `compose/build/outputs/apk/release/compose-release.apk`. Release builds (optimized), signed with the debug key for sideloading.
