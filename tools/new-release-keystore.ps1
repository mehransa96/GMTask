<#
.SYNOPSIS
  Creates the permanent GMTask Android release keystore, once, on your own PC.

.DESCRIPTION
  - Generates gmtask-release.jks (RSA 4096, valid 100 years) with keytool.
  - Prints the SHA-1 and SHA-256 fingerprints Google sign-in needs and saves them next to it.
  - Copies the keystore as base64 to the clipboard for the GMTASK_KEYSTORE_BASE64 GitHub secret.
  The password is passed to keytool through an environment variable, never on the command line,
  and is removed again at the end. Nothing is uploaded anywhere.

  Usage (PowerShell, in the folder where you want the key):
    powershell -ExecutionPolicy Bypass -File new-release-keystore.ps1
  See docs/RELEASE_SIGNING.md.
#>
param(
    [string]$Out = "gmtask-release.jks",
    [string]$Alias = "gmtask"
)
$ErrorActionPreference = "Stop"

function Find-Keytool {
    $candidates = @()
    if ($env:JAVA_HOME) { $candidates += Join-Path $env:JAVA_HOME "bin\keytool.exe" }
    $candidates += "$env:ProgramFiles\Android\Android Studio\jbr\bin\keytool.exe"
    $candidates += "$env:ProgramFiles\Android\Android Studio\jre\bin\keytool.exe"
    $candidates += "$env:LOCALAPPDATA\Programs\Android Studio\jbr\bin\keytool.exe"
    foreach ($c in $candidates) { if (Test-Path $c) { return $c } }
    $cmd = Get-Command keytool -ErrorAction SilentlyContinue
    if ($cmd) { return $cmd.Source }
    throw "keytool was not found. Install Android Studio or a JDK 17+ (e.g. Temurin), or set JAVA_HOME."
}

function Read-Password([string]$prompt) {
    $secure = Read-Host $prompt -AsSecureString
    $bstr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure)
    try { return [Runtime.InteropServices.Marshal]::PtrToStringBSTR($bstr) }
    finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($bstr) }
}

if (Test-Path $Out) {
    throw "$Out already exists. Never replace a release key that was used for a published version; keep using it."
}
$keytool = Find-Keytool
Write-Host "Using $keytool"

$pw = Read-Password "Choose a keystore password (at least 8 characters)"
if ($pw.Length -lt 8) { throw "The password must be at least 8 characters." }
$pw2 = Read-Password "Repeat the password"
if ($pw -ne $pw2) { throw "The passwords do not match." }

$env:GMTASK_KS_PW = $pw
try {
    & $keytool -genkeypair -keystore $Out -storetype PKCS12 -alias $Alias `
        -keyalg RSA -keysize 4096 -validity 36500 `
        -dname "CN=GMTask, O=Mehran Sabzali, C=IR" `
        -storepass:env GMTASK_KS_PW -keypass:env GMTASK_KS_PW
    if ($LASTEXITCODE -ne 0) { throw "keytool could not create the keystore." }

    $listing = & $keytool -list -v -keystore $Out -alias $Alias -storepass:env GMTASK_KS_PW
    $sha1 = ($listing | Select-String -Pattern "SHA1:\s*(\S+)").Matches[0].Groups[1].Value
    $sha256 = ($listing | Select-String -Pattern "SHA256:\s*(\S+)").Matches[0].Groups[1].Value
} finally {
    Remove-Item Env:\GMTASK_KS_PW -ErrorAction SilentlyContinue
}

$fingerprints = "GMTask release key ($Out, alias $Alias)`r`nSHA-1:   $sha1`r`nSHA-256: $sha256`r`n"
$fpFile = [IO.Path]::ChangeExtension($Out, ".fingerprints.txt")
Set-Content -Path $fpFile -Value $fingerprints -Encoding UTF8

$base64 = [Convert]::ToBase64String([IO.File]::ReadAllBytes((Resolve-Path $Out)))
Set-Clipboard -Value $base64

Write-Host ""
Write-Host "Done." -ForegroundColor Green
Write-Host $fingerprints
Write-Host "Saved the fingerprints to $fpFile (they are not secret)."
Write-Host ""
Write-Host "The keystore in base64 is now on the clipboard. Add these GitHub secrets"
Write-Host "(repository > Settings > Secrets and variables > Actions > New repository secret):"
Write-Host "  GMTASK_KEYSTORE_BASE64    paste the clipboard"
Write-Host "  GMTASK_KEYSTORE_PASSWORD  the password you chose"
Write-Host "  GMTASK_KEY_ALIAS          $Alias"
Write-Host "  GMTASK_KEY_PASSWORD       the same password"
Write-Host ""
Write-Host "BACK UP $Out AND THE PASSWORD NOW (password manager + a second copy offline)." -ForegroundColor Yellow
Write-Host "If they are lost, no future version can update the installed app."
