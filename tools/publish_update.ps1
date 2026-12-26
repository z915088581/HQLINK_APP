param(
    [Parameter(Mandatory = $true)][string]$ReleaseJson,
    [Parameter(Mandatory = $true)][string]$ApkUrl,
    [Parameter(Mandatory = $true)][string]$Notes,
    [switch]$Force,
    [string]$LocalUpdateFile = "",
    [string]$RemoteUser = "admin",
    [Parameter(Mandatory = $true)][string]$RemoteHost,
    [string]$RemotePass = "",
    [string]$SshKeyFile = "",
    [string]$RemoteDir = "/opt/hongqilink",
    [string]$ApiBase = "https://moibox.fnos.net/hqapi"
)

# 发版发布脚本：读取 release-<code>.json，复核 CDN 上的 APK 大小/SHA-256，
# 生成 update.json，备份并上传到服务端，再拉取线上签名更新清单确认版本已生效。
# 用法：
#   pwsh tools/publish_update.ps1 -ReleaseJson $env:TEMP\hq_release_206\release-206.json `
#     -ApkUrl https://aka.doubaocdn.com/s/xxxx -Notes "更新说明" `
#     -LocalUpdateFile ..\_tools\moibox\update.json `
#     -RemoteHost <ip> -RemotePass <pass>

$ErrorActionPreference = "Stop"
$rel = Get-Content -LiteralPath $ReleaseJson -Raw | ConvertFrom-Json
$code = [int]$rel.versionCode
$verName = [string]$rel.versionName
$size = [long]$rel.size
$sha = ([string]$rel.sha256).Trim().ToLowerInvariant()
$apk = [string]$rel.file
if (-not (Test-Path -LiteralPath $apk)) { throw "找不到本地产物: $apk" }
$localItem = Get-Item -LiteralPath $apk
$localSha = (Get-FileHash -LiteralPath $apk -Algorithm SHA256).Hash.ToLowerInvariant()
if ($localItem.Length -ne $size -or $localSha -ne $sha) { throw "本地 APK 与 release JSON 不一致" }
if (-not $ApkUrl.StartsWith("https://")) { throw "APK 地址必须为 https://" }

Write-Host "[1/4] 下载并复核 CDN 安装包大小与 SHA-256..."
$tmp = Join-Path $env:TEMP ("hq_publish_" + [Guid]::NewGuid().ToString("N"))
New-Item -ItemType Directory -Path $tmp | Out-Null
try {
    $dl = Join-Path $tmp "download.apk"
    & curl.exe -L --fail --silent --show-error --max-time 180 -o $dl $ApkUrl
    if ($LASTEXITCODE -ne 0) { throw "CDN 下载失败: $ApkUrl" }
    $dlItem = Get-Item -LiteralPath $dl
    $dlSha = (Get-FileHash -LiteralPath $dl -Algorithm SHA256).Hash.ToLowerInvariant()
    if ($dlItem.Length -ne $size) { throw "CDN 大小不一致: 期望 $size 实际 $($dlItem.Length)" }
    if ($dlSha -ne $sha) { throw "CDN SHA-256 不一致: 期望 $sha 实际 $dlSha" }
    Write-Host "      CDN 校验通过: $size bytes / $sha"

    $manifest = [ordered]@{
        versionCode = $code
        versionName = $verName
        url = $ApkUrl
        size = $size
        sha256 = $sha
        notes = $Notes.Trim()
        force = [bool]$Force
    }
    $json = ($manifest | ConvertTo-Json -Compress)
    if ($LocalUpdateFile) {
        $local = $LocalUpdateFile
        if (-not [IO.Path]::IsPathRooted($local)) { $local = Join-Path (Get-Location) $local }
        [IO.File]::WriteAllText($local, $json, (New-Object Text.UTF8Encoding($false)))
        Write-Host "[2/4] 已写入本地更新清单: $local"
    } else {
        Write-Host "[2/4] 未指定 -LocalUpdateFile，跳过本地写入"
    }
    $upd = Join-Path $tmp "update.json"
    [IO.File]::WriteAllText($upd, $json, (New-Object Text.UTF8Encoding($false)))
    Write-Host "[3/4] 上传更新清单到 $RemoteDir ..."
    $stamp = Get-Date -Format "yyyyMMdd-HHmmss"
    $remoteCmd = "echo '$RemotePass' | sudo -S -p '' sh -c 'cp $RemoteDir/update.json $RemoteDir/update.json.bak-$stamp 2>/dev/null || true; cp /tmp/hq-update.json $RemoteDir/update.json; chmod 644 $RemoteDir/update.json'"
    if ($SshKeyFile) {
        $known = Join-Path $env:TEMP "known_hosts_hq"
        $sshOpts = @("-i", $SshKeyFile, "-o", "StrictHostKeyChecking=no", "-o", "UserKnownHostsFile=$known", "-o", "BatchMode=yes")
        & scp @sshOpts $upd "${RemoteUser}@${RemoteHost}:/tmp/hq-update.json" 2>&1 | Out-Null
        if ($LASTEXITCODE -ne 0) { throw "上传 update.json 失败 (scp key)" }
        $out = & ssh @sshOpts "${RemoteUser}@${RemoteHost}" $remoteCmd 2>&1
        if ($LASTEXITCODE -ne 0) { throw "部署 update.json 失败: $out" }
    } else {
        $pscp = "C:\Program Files\PuTTY\pscp.exe"
        $plink = "C:\Program Files\PuTTY\plink.exe"
        if (-not (Test-Path $pscp) -or -not (Test-Path $plink)) { throw "未找到 pscp/plink" }
        & $pscp -batch -pw $RemotePass $upd "${RemoteUser}@${RemoteHost}:/tmp/hq-update.json" 2>&1 | Out-Null
        if ($LASTEXITCODE -ne 0) { throw "上传 update.json 失败" }
        $out = & $plink -batch -pw $RemotePass "${RemoteUser}@${RemoteHost}" "echo $RemotePass | sudo -S -p '' sh -c 'cp $RemoteDir/update.json $RemoteDir/update.json.bak-$stamp 2>/dev/null || true; cp /tmp/hq-update.json $RemoteDir/update.json; chmod 644 $RemoteDir/update.json'" 2>&1
        if ($LASTEXITCODE -ne 0) { throw "部署 update.json 失败: $out" }
    }

    Write-Host "[4/4] 复核线上签名更新清单..."
    $m = Invoke-RestMethod "$ApiBase/api/hq/update/manifest" -TimeoutSec 20
    if (-not $m.ok -or -not $m.payload) { throw "线上更新清单接口不可用" }
    $plain = [Text.Encoding]::UTF8.GetString([Convert]::FromHexString([string]$m.payload))
    $p = $plain | ConvertFrom-Json
    if ([int]$p.versionCode -ne $code -or [string]$p.sha256 -ne $sha -or [string]$p.url -ne $ApkUrl) {
        throw "线上更新清单内容与发布信息不一致: $plain"
    }
    Write-Host "[发布完成] v$verName ($code) 已上线；CDN、更新清单、签名接口均校验通过。"
    Write-Host "为方便排查，本次临时目录保留: $tmp"
    $tmp = $null
} finally {
    if ($tmp -and (Test-Path $tmp)) { Remove-Item -Recurse -Force $tmp -ErrorAction SilentlyContinue }
}