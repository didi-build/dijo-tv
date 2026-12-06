# Spike 002-004 test app (throwaway)

One test app for three questions: Home capture (002), self-update (003) and HDMI input switching (004). See [the test plan](../../docs/spikes/002-004-system-checks.md). Delete this folder once results are recorded.

Build: `./build-chain.sh` (JDK 17+, Android SDK platform 35, `local.properties` with `sdk.dir`). It builds v3, then v2 carrying v3, then v1 carrying v2, all signed with one throwaway spike key (`spike.jks`, git-ignored, never the real release key). Install `out/spike-2-4-v1.apk` on the TV.
