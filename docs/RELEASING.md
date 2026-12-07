# Releasing dijo-tv

How a new version reaches Kojo's TV, and how the release key is made and kept. See [ARCHITECTURE.md §10](ARCHITECTURE.md#10-remote-updates).

## Publishing a version

A release happens in one of three ways. Each runs the same checks as CI, builds a release APK signed with the release key, checks it was signed by the pinned key, writes `update.json`, and publishes a GitHub Release with both files:

1. **Merge to `main`** a change to the app. The version is the last full release plus one patch (1.0.4 → 1.0.5). Changes to docs, `tv-config/` (the TV fetches the config itself), scripts and workflows never make a release.
2. **Run workflow:** repo **Actions › Release › Run workflow**, also from a phone. Same next-patch version, from `main` as it is.
3. **A tag** for a chosen version: `gh api repos/didi-build/dijo-tv/git/refs -f ref=refs/tags/v1.1.0 -f sha=<commit on main>` (or `git tag v1.1.0 && git push origin v1.1.0`). Use it for a new minor or major version; Claude's cloud sessions can't push tags, so they hand this command over.

The TV checks every 12 hours (or right away with Settings › Check for updates), downloads quietly, and shows the gear dot. Kojo presses Install when he likes. Because merging means shipping, nothing is merged to `main` without your OK.

A tag with a label, such as `v1.0.1-rc1`, publishes a **pre-release**. Pre-releases are never "latest", so the TV never sees them: use them to try the pipeline or a build.

Versions only go up: `versionCode` comes from the tag (1.2.3 → 1002003), and Android refuses a lower one. To roll back, publish the old code under a higher version.

## The release key (once, before the first release)

**If this key is lost, dijo-tv can never be updated again** without uninstalling it on the TV, in person. It lives in three places: GitHub secrets (for the workflow; they can't be read back), your password manager, and one offline copy. Never in the repo, never pasted into a chat, never made in a cloud session.

**Easiest: one script.** On Windows, run `powershell -ExecutionPolicy Bypass -File scripts\new-release-key.ps1`. It asks for the repo (`owner/name`, any repo, again for the next one), makes the key in a temporary folder, sets the two GitHub secrets, shows the password once and opens the folder so you save both in your password manager and the file on a USB stick, then deletes the folder once you type `saved`. It refuses a repo that already has a release key. At the end it prints the fingerprints: the only thing to send on.

**By hand:** you need `keytool`, which comes with Java. On Windows, Android Studio has one at `C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe`; any JDK 17+ works too.

1. **Password.** In your password manager, create an entry "dijo-tv release key" and generate a 32-character password with **letters and digits only** (no symbols, so nothing breaks in a terminal).
2. **Key.** In a terminal, in a folder of your own (not the repo):

   ```
   keytool -genkeypair -keystore dijo-release.jks -storetype PKCS12 -alias dijo -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=dijo-tv"
   ```

   Paste the password when asked (twice). It is not shown and not saved in your terminal history.
3. **Fingerprint.** Run the line below, enter the password, and copy the `SHA256:` line. The fingerprint is public: it goes in the repo so every release is checked against it.

   ```
   keytool -list -v -keystore dijo-release.jks -alias dijo
   ```
4. **Backups.** Attach `dijo-release.jks` to the password manager entry, and copy it to one offline place (a USB stick kept somewhere safe).
5. **GitHub secrets.** Copy the key file as text:
   - Windows PowerShell: `[Convert]::ToBase64String([IO.File]::ReadAllBytes("$PWD\dijo-release.jks")) | Set-Clipboard`
   - macOS: `base64 -i dijo-release.jks | pbcopy`

   Then in GitHub: repo **Settings › Secrets and variables › Actions › New repository secret**, twice:
   - `DIJO_KEYSTORE_BASE64`: paste the clipboard.
   - `DIJO_KEYSTORE_PASSWORD`: the password.
6. **Pin it.** Put the fingerprint in `release/signing-cert-sha256.txt` (or send it to Claude to do). From then on, a release signed with any other key fails before it is published.
7. **Prove it.** Push a pre-release tag such as `v1.0.0-rc1` and check the release appears with `dijo-tv-1.0.0.apk` and `update.json`.

## Install day (first install)

The first install is by hand: send the APK from the `v1.0.0` release to the TV (Send Files to TV), install it, and allow "Install unknown apps" for dijo-tv once, so it can install its own updates. Every version after that arrives on its own.
