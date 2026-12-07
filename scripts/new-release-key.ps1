<#
.SYNOPSIS
  Creates an app's release signing key on THIS computer, uploads it to a repo's GitHub Actions
  secrets, and prints its public fingerprint. Once per app, ever. See docs/RELEASING.md.

.DESCRIPTION
  Asks for a repo (owner/name), then:
    1. generates a strong random password (letters and digits; never on a command line);
    2. creates the key (PKCS12, RSA 4096, alias "dijo", valid ~27 years) in a temporary folder;
    3. sets the repo secrets DIJO_KEYSTORE_BASE64 and DIJO_KEYSTORE_PASSWORD with the gh CLI;
    4. shows the password once and opens the folder, so you save both in your password manager
       (and the key file on a USB stick): GitHub secrets can't be read back, so they are not a backup;
    5. once you type "saved", deletes the temporary folder. Nothing is left on this computer.
  Repeat for more repos; an empty answer finishes and prints every fingerprint (public).

  It refuses a repo that already has DIJO_KEYSTORE_BASE64: replacing a release key means the
  installed app can never be updated again.

.EXAMPLE
  powershell -ExecutionPolicy Bypass -File .\new-release-key.ps1

.NOTES
  Needs: Java's keytool (comes with Android Studio) and the GitHub CLI "gh", signed in (gh auth login).
#>
[CmdletBinding()]
param()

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

function Assert-RepoReady([string]$repo) {
    $existing = Invoke-Native "gh" @("secret", "list", "-R", $repo)
    if ($existing.Code -ne 0) { throw "Can't read secrets of $repo (does it exist, and are you an admin?): $($existing.Output -join ' ')" }
    if (($existing.Output -join "`n") -match "DIJO_KEYSTORE_BASE64") {
        throw "$repo already has DIJO_KEYSTORE_BASE64. Not replacing an existing release key."
    }
}

function New-ReleaseKey([string]$repo, [string]$keytool) {
    $app = ($repo -split "/")[-1]
    Write-Host ""
    Write-Host "=== $repo ===" -ForegroundColor Cyan
    Assert-RepoReady $repo

    $work = Join-Path ([IO.Path]::GetTempPath()) ("release-key-" + [guid]::NewGuid().ToString("N").Substring(0, 8))
    New-Item -ItemType Directory -Path $work | Out-Null
    $keyFile = Join-Path $work "$app-release.jks"
    $password = New-Password
    $secretsSet = $false
    $backedUp = $false
    try {
        # keytool reads the password from an environment variable, so it never appears on a command line.
        $env:RELEASE_KEY_PASSWORD = $password
        try {
            $made = Invoke-Native $keytool @("-genkeypair", "-keystore", $keyFile, "-storetype", "PKCS12", "-alias", "dijo",
                "-keyalg", "RSA", "-keysize", "4096", "-validity", "10000", "-dname", "CN=$app",
                "-storepass:env", "RELEASE_KEY_PASSWORD", "-keypass:env", "RELEASE_KEY_PASSWORD")
            if ($made.Code -ne 0 -or -not (Test-Path $keyFile)) { throw "keytool could not create the key: $($made.Output -join ' ')" }

            $listing = Invoke-Native $keytool @("-list", "-v", "-keystore", $keyFile, "-alias", "dijo", "-storepass:env", "RELEASE_KEY_PASSWORD")
            $line = $listing.Output | Where-Object { $_ -match "SHA256:" } | Select-Object -First 1
            if (-not $line) { throw "Could not read the key's fingerprint." }
            $fingerprint = ($line -replace ".*SHA256:\s*", "").Trim()
        } finally {
            Remove-Item Env:RELEASE_KEY_PASSWORD -ErrorAction SilentlyContinue
        }

        $base64 = [Convert]::ToBase64String([IO.File]::ReadAllBytes($keyFile))
        foreach ($secret in @(@("DIJO_KEYSTORE_BASE64", $base64), @("DIJO_KEYSTORE_PASSWORD", $password))) {
            $set = Invoke-Native "gh" @("secret", "set", $secret[0], "-R", $repo, "--body", $secret[1])
            if ($set.Code -ne 0) { throw "Could not set $($secret[0]) on ${repo}: $($set.Output -join ' ')" }
        }
        $secretsSet = $true
        Write-Host "Secrets set on ${repo}: DIJO_KEYSTORE_BASE64, DIJO_KEYSTORE_PASSWORD"
        Write-Host "Fingerprint (public, send this on): $fingerprint" -ForegroundColor Green

        # The backup: GitHub secrets can't be read back, so this is the only chance to keep a copy.
        Write-Host ""
        Write-Host "BACKUP NOW. This is the only copy outside GitHub, and GitHub can't give it back." -ForegroundColor Yellow
        Write-Host "  1. In your password manager, create an entry '$app release key'."
        Write-Host "  2. Password (shown once): $password" -ForegroundColor Yellow
        Write-Host "  3. Attach the file $app-release.jks from the folder that just opened."
        Write-Host "  4. Copy the same file to your USB stick."
        try { Invoke-Item $work } catch { Write-Host "  (Open this folder yourself: $work)" }
        do {
            $answer = Read-Host "Type 'saved' once the password and the file are in your password manager"
        } while ($answer -ne "saved")
        $backedUp = $true
        Clear-Host
        Write-Host "${repo}: key made, secrets set, backup confirmed."
        Write-Host "Fingerprint (public, send this on): $fingerprint" -ForegroundColor Green
        return $fingerprint
    } finally {
        if ($secretsSet -and -not $backedUp) {
            # Stopped after the upload but before the backup: deleting now would lose the only copy.
            Write-Host ""
            Write-Host "Stopped before the backup was confirmed. The key is kept in $work" -ForegroundColor Red
            Write-Host "Back it up (with its password from above), then delete that folder yourself." -ForegroundColor Red
        } else {
            # Backed up, or nothing uploaded yet: never leave a key lying in the temp folder.
            Remove-Item -Recurse -Force $work -ErrorAction SilentlyContinue
        }
        $password = $null
    }
}

$keytool = Find-Keytool
Assert-Gh

$results = [ordered]@{}
while ($true) {
    $repo = (Read-Host "GitHub repo for a new release key, as owner/name (Enter to finish)").Trim()
    if (-not $repo) { break }
    if ($repo -notmatch "^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$") { Write-Host "That isn't owner/name, try again." -ForegroundColor Red; continue }
    if ($results.Contains($repo)) { Write-Host "Already done in this run." -ForegroundColor Red; continue }
    $results[$repo] = New-ReleaseKey $repo $keytool
}

if ($results.Count -eq 0) { Write-Host "No keys made."; exit 0 }
Write-Host ""
Write-Host "Done. Nothing was left on this computer. Fingerprints (public, send these to Claude):" -ForegroundColor Green
foreach ($k in $results.Keys) { Write-Host "  ${k}: $($results[$k])" }
