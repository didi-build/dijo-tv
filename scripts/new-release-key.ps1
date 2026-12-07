<#
.SYNOPSIS
  Creates an app's release signing key on THIS computer, uploads it to the repo's GitHub Actions
  secrets, and prints its public fingerprint. Run once per app, ever. See docs/RELEASING.md.

.DESCRIPTION
  For each app it:
    1. generates a strong random password (letters and digits);
    2. creates the key (PKCS12, RSA 4096, alias "dijo", valid ~27 years) in -OutDir;
    3. sets the repo secrets DIJO_KEYSTORE_BASE64 and DIJO_KEYSTORE_PASSWORD with the gh CLI;
    4. prints the SHA-256 fingerprint (public: send it to Claude so releases are checked against it);
    5. shows the password ONCE, so you can save it with the key file in your password manager.

  It refuses to overwrite an existing key file or existing secrets: a replaced release key means
  the installed app can never be updated again.

.EXAMPLE
  .\new-release-key.ps1
  .\new-release-key.ps1 -GamesRepo didi-build/dijo-games
  .\new-release-key.ps1 -SkipTv -GamesRepo didi-build/dijo-games

.NOTES
  Needs: Java's keytool (comes with Android Studio) and the GitHub CLI "gh", signed in (gh auth login).
#>
[CmdletBinding()]
param(
    [string]$TvRepo = "didi-build/dijo-tv",
    [string]$GamesRepo = "",
    [switch]$SkipTv,
    [string]$OutDir = (Join-Path $HOME "dijo-release-keys")
)

$ErrorActionPreference = "Stop"

# Runs a program and returns its output lines (stdout and stderr) as text. Windows PowerShell 5.1
# would otherwise treat any stderr line (keytool prints progress there) as a fatal error.
function Invoke-Native([string]$exe, [string[]]$arguments) {
    $previous = $ErrorActionPreference
    $ErrorActionPreference = "Continue"
    try {
        $output = & $exe @arguments 2>&1 | ForEach-Object { "$_" }
        return [pscustomobject]@{ Code = $LASTEXITCODE; Output = @($output) }
    } finally {
        $ErrorActionPreference = $previous
    }
}

function Find-Keytool {
    $onPath = Get-Command keytool -ErrorAction SilentlyContinue
    if ($onPath) { return $onPath.Source }
    $candidates = @(
        "$env:ProgramFiles\Android\Android Studio\jbr\bin\keytool.exe",
        "$env:LOCALAPPDATA\Programs\Android Studio\jbr\bin\keytool.exe"
    )
    if ($env:JAVA_HOME) { $candidates = @("$env:JAVA_HOME\bin\keytool.exe") + $candidates }
    foreach ($c in $candidates) { if (Test-Path $c) { return $c } }
    throw "keytool not found. Install Android Studio (it includes Java), or a JDK 17+, then run this again."
}

function Assert-Gh {
    if (-not (Get-Command gh -ErrorAction SilentlyContinue)) {
        throw "The GitHub CLI 'gh' is not installed: https://cli.github.com, then run 'gh auth login'."
    }
    if ((Invoke-Native "gh" @("auth", "status")).Code -ne 0) { throw "gh is not signed in. Run 'gh auth login' first." }
}

# 32 characters from A-Z a-z 0-9, from the OS's cryptographic random generator (no modulo bias).
function New-Password([int]$length = 32) {
    $alphabet = [char[]]"ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789"
    $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    $bytes = New-Object byte[] 1
    $chars = New-Object System.Collections.Generic.List[char]
    while ($chars.Count -lt $length) {
        $rng.GetBytes($bytes)
        if ($bytes[0] -lt 248) { $chars.Add($alphabet[$bytes[0] % 62]) } # 248 = 4 * 62
    }
    $rng.Dispose()
    return -join $chars
}

function New-ReleaseKey([string]$app, [string]$repo, [string]$keytool) {
    Write-Host ""
    Write-Host "=== $app  ($repo) ===" -ForegroundColor Cyan

    $keyFile = Join-Path $OutDir "$app-release.jks"
    if (Test-Path $keyFile) { throw "$keyFile already exists. Not overwriting a release key." }

    $existing = Invoke-Native "gh" @("secret", "list", "-R", $repo)
    if ($existing.Code -ne 0) { throw "Can't read secrets of $repo (does it exist, and are you an admin?): $($existing.Output -join ' ')" }
    if (($existing.Output -join "`n") -match "DIJO_KEYSTORE_BASE64") {
        throw "$repo already has DIJO_KEYSTORE_BASE64. Not replacing an existing release key."
    }

    $password = New-Password
    # keytool reads the password from an environment variable, so it never appears on a command line.
    $env:DIJO_NEW_KEY_PASSWORD = $password
    try {
        $made = Invoke-Native $keytool @("-genkeypair", "-keystore", $keyFile, "-storetype", "PKCS12", "-alias", "dijo",
            "-keyalg", "RSA", "-keysize", "4096", "-validity", "10000", "-dname", "CN=$app",
            "-storepass:env", "DIJO_NEW_KEY_PASSWORD", "-keypass:env", "DIJO_NEW_KEY_PASSWORD")
        if ($made.Code -ne 0 -or -not (Test-Path $keyFile)) { throw "keytool could not create the key: $($made.Output -join ' ')" }

        $listing = Invoke-Native $keytool @("-list", "-v", "-keystore", $keyFile, "-alias", "dijo", "-storepass:env", "DIJO_NEW_KEY_PASSWORD")
        $line = $listing.Output | Where-Object { $_ -match "SHA256:" } | Select-Object -First 1
        if (-not $line) { throw "Could not read the key's fingerprint." }
        $fingerprint = ($line -replace ".*SHA256:\s*", "").Trim()
    } finally {
        Remove-Item Env:DIJO_NEW_KEY_PASSWORD -ErrorAction SilentlyContinue
    }

    $base64 = [Convert]::ToBase64String([IO.File]::ReadAllBytes($keyFile))
    foreach ($secret in @(@("DIJO_KEYSTORE_BASE64", $base64), @("DIJO_KEYSTORE_PASSWORD", $password))) {
        $set = Invoke-Native "gh" @("secret", "set", $secret[0], "-R", $repo, "--body", $secret[1])
        if ($set.Code -ne 0) { throw "Could not set $($secret[0]) on ${repo}: $($set.Output -join ' ')" }
    }

    Set-Content -Path (Join-Path $OutDir "$app-fingerprint.txt") -Value $fingerprint

    Write-Host "Key file:     $keyFile"
    Write-Host "Secrets set:  DIJO_KEYSTORE_BASE64, DIJO_KEYSTORE_PASSWORD on $repo"
    Write-Host "Fingerprint:  $fingerprint  (public: send this to Claude)" -ForegroundColor Green
    Write-Host ""
    Write-Host "PASSWORD (shown once): $password" -ForegroundColor Yellow
    Write-Host "Save it now in your password manager, entry '$app release key', and attach $app-release.jks to it."
    Read-Host "Press Enter once it is saved"
    Clear-Host
    return $fingerprint
}

$keytool = Find-Keytool
Assert-Gh
New-Item -ItemType Directory -Force -Path $OutDir | Out-Null

$results = [ordered]@{}
if (-not $SkipTv) { $results["dijo-tv"] = New-ReleaseKey "dijo-tv" $TvRepo $keytool }
if ($GamesRepo) { $results["dijo-games"] = New-ReleaseKey "dijo-games" $GamesRepo $keytool }
if ($results.Count -eq 0) { throw "Nothing to do: pass -GamesRepo, or leave out -SkipTv." }

Write-Host ""
Write-Host "Done. Fingerprints (public, also saved in $OutDir):" -ForegroundColor Green
foreach ($k in $results.Keys) { Write-Host "  ${k}: $($results[$k])" }
Write-Host ""
Write-Host "Last steps:"
Write-Host "  1. Copy the .jks file(s) in $OutDir to one offline place (a USB stick kept somewhere safe)."
Write-Host "  2. Check each password manager entry has its password AND its .jks file attached."
Write-Host "  3. Send the fingerprint(s) above to Claude."
