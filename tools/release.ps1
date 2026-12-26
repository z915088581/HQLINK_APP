param(
    [Parameter(Mandatory = $true)][int]$VersionCode,
    [string]$VersionName = "",
    [Parameter(Mandatory = $true)][string]$AttestKeyFile,
    [Parameter(Mandatory = $true)][string]$TokenPubKeyFile,
    [Parameter(Mandatory = $true)][string]$TokenNextPubKeyFile,
    [Parameter(Mandatory = $true)][string]$Keystore,
    [string]$KeyAlias = "hqzl",
    [string]$StorePass = "hqzl123",
    [string]$KeyPass = "hqzl123",
    [string]$OutDir = "",
    [string]$PythonExe = "",
    [switch]$UpdateManifest,
    [switch]$SkipSecurityScan
)

$ErrorActionPreference = "Stop"
if (-not $VersionName) { $VersionName = "0.0.0.$VersionCode" }
$repo = Split-Path -Parent $PSScriptRoot
$sdk = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { "C:\Users\wlzjf\AppData\Local\Android\Sdk" }
$bt = Join-Path $sdk "build-tools\35.0.0"
$javaHome = if ($env:JAVA_HOME) { $env:JAVA_HOME } else { "D:\dev\jdk17\jdk-17.0.21.1+2" }
$env:JAVA_HOME = $javaHome
$env:ANDROID_HOME = $sdk
if (-not $env:ANDROID_NDK_HOME) { $env:ANDROID_NDK_HOME = Join-Path $sdk "ndk\28.2.13676358" }
if (-not $env:GRADLE_USER_HOME) { $env:GRADLE_USER_HOME = "D:\dev\gradle-home-89" }
if (-not $env:CARGO_HOME) { $env:CARGO_HOME = "D:\dev\cargo" }
if (-not $env:RUSTUP_HOME) { $env:RUSTUP_HOME = "D:\dev\rustup" }
if (-not $env:CARGO_NET_OFFLINE) { $env:CARGO_NET_OFFLINE = "true" }
$rustBin = "D:\dev\rustup\toolchains\1.85.1-x86_64-pc-windows-gnu\bin"
$env:PATH = "$rustBin;$javaHome\bin;$env:PATH"
$env:HQLINK_ATTEST_KEY_FILE = (Resolve-Path $AttestKeyFile).Path
$env:HQLINK_TOKEN_PUBKEY_FILE = (Resolve-Path $TokenPubKeyFile).Path
$env:HQLINK_TOKEN_NEXT_PUBKEY_FILE = (Resolve-Path $TokenNextPubKeyFile).Path
if (-not $PythonExe) {
    $envPy = Get-Command python -ErrorAction SilentlyContinue
    if ($envPy) { $PythonExe = $envPy.Source }
}
if ($PythonExe) { $env:HQLINK_PYTHON = $PythonExe }
if (-not $OutDir) { $OutDir = Join-Path $env:TEMP "hqlink-release-$VersionCode" }
New-Item -ItemType Directory -Force -Path $OutDir | Out-Null

$releaseDir = Join-Path $repo "app\build\outputs\apk\release"
if (Test-Path $releaseDir) {
    Get-ChildItem $releaseDir -File -ErrorAction SilentlyContinue | Remove-Item -Force -ErrorAction SilentlyContinue
}

Push-Location $repo
try {
    & .\gradlew.bat assembleRelease "-PhqVersionCode=$VersionCode" "-PhqVersionName=$VersionName" --console=plain
    if ($LASTEXITCODE -ne 0) { throw "Gradle assembleRelease failed ($LASTEXITCODE)" }
} finally {
    Pop-Location
}

$unsigned = Join-Path $releaseDir "app-release-unsigned.apk"
if (-not (Test-Path $unsigned)) { throw "Missing release APK: $unsigned" }
$aligned = Join-Path $OutDir "hqlink-$VersionCode-aligned.apk"
$final = Join-Path $OutDir "hqlink-$VersionName-release.apk"
& (Join-Path $bt "zipalign.exe") -f 4 $unsigned $aligned
if ($LASTEXITCODE -ne 0) { throw "zipalign failed" }
& (Join-Path $bt "apksigner.bat") sign --ks $Keystore --ks-key-alias $KeyAlias `
    --ks-pass "pass:$StorePass" --key-pass "pass:$KeyPass" --out $final $aligned
if ($LASTEXITCODE -ne 0) { throw "apksigner failed" }
& (Join-Path $bt "apksigner.bat") verify $final
if ($LASTEXITCODE -ne 0) { throw "apksigner verify failed" }

$certOut = & (Join-Path $bt "apksigner.bat") verify --print-certs $final 2>&1
$official = "c3891b2f78ae591f3c5d08b91a867ea4eebe711f9cc4f3273b1c43c13123e214"
if (-not ($certOut -match $official)) { throw "Signer certificate is not the official release certificate" }

if (-not $SkipSecurityScan) {
    if (-not $PythonExe) { throw "PythonExe is required for security scan (or pass -SkipSecurityScan)" }
    & $PythonExe (Join-Path $repo "tools\security_scan.py") --apk $final `
        --attest-key-file $env:HQLINK_ATTEST_KEY_FILE --token-key-file $env:HQLINK_TOKEN_PUBKEY_FILE --no-history
    if ($LASTEXITCODE -ne 0) { throw "security_scan.py failed" }
}

$item = Get-Item $final
$sha = (Get-FileHash $final -Algorithm SHA256).Hash.ToLowerInvariant()
$result = [ordered]@{
    versionCode = $VersionCode
    versionName = $VersionName
    file = $item.FullName
    size = $item.Length
    sha256 = $sha
    signerSha256 = $official
}
if ($UpdateManifest) {
    $manifest = [ordered]@{
        versionCode = $VersionCode
        versionName = $VersionName
        url = ""
        size = $item.Length
        sha256 = $sha
        notes = ""
        force = $false
    }
    $manifestPath = Join-Path $OutDir "update-$VersionCode.json"
    $manifest | ConvertTo-Json | Set-Content -LiteralPath $manifestPath -Encoding UTF8
    $result.manifestTemplate = $manifestPath
}
$result | ConvertTo-Json | Tee-Object -FilePath (Join-Path $OutDir "release-$VersionCode.json")