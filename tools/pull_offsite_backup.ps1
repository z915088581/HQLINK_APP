param(
    [string]$KeyFile = "C:\Users\wlzjf\Doubao\chats\2026-12-12\new-chat\_tools\moibox\ssh_admin_ed25519",
    [string]$RemoteUser = "admin",
    [string]$RemoteHost = "192.168.3.100",
    [string]$RemoteDir = "/opt/hongqilink/backups",
    [string]$DestDir = "C:\Users\wlzjf\Doubao\HongqiLINK-backups",
    [int]$Keep = 14
)

# 异地备份拉取：通过 SSH 密钥把服务器最新一份数据备份拉到本机保存，保留最近 N 份。
$ErrorActionPreference = "Stop"
if (-not (Test-Path -LiteralPath $KeyFile)) { throw "找不到 SSH 私钥: $KeyFile" }
New-Item -ItemType Directory -Force -Path $DestDir | Out-Null
$known = Join-Path $env:TEMP "known_hosts_hq"
$sshOpts = @("-i", $KeyFile, "-o", "StrictHostKeyChecking=no", "-o", "UserKnownHostsFile=$known", "-o", "BatchMode=yes", "-o", "ConnectTimeout=15")

$latest = (& ssh @sshOpts "$RemoteUser@$RemoteHost" "ls -1t $RemoteDir/hqlink-data-*.tar.gz 2>/dev/null | head -1") | Select-Object -First 1
$latest = ($latest | Out-String).Trim()
if (-not $latest) { throw "服务器上还没有可拉取的备份" }
$name = Split-Path -Leaf $latest
$local = Join-Path $DestDir $name
& scp @sshOpts "${RemoteUser}@${RemoteHost}:$latest" $local | Out-Null
if ($LASTEXITCODE -ne 0 -or -not (Test-Path -LiteralPath $local)) { throw "拉取备份失败: $latest" }
$item = Get-Item -LiteralPath $local
if ($item.Length -lt 100) { throw "备份文件异常为空: $local" }
$sha = (Get-FileHash -LiteralPath $local -Algorithm SHA256).Hash.ToLowerInvariant()
Write-Output ("[异地备份成功] {0} ({1} bytes, sha256={2})" -f $local, $item.Length, $sha)
Get-ChildItem -LiteralPath $DestDir -Filter "hqlink-data-*.tar.gz" | Sort-Object LastWriteTime -Descending | Select-Object -Skip $Keep | Remove-Item -Force -ErrorAction SilentlyContinue