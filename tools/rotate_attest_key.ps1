param(
    [Parameter(Mandatory = $true)][string]$KeyDir,
    [switch]$Apply,
    [switch]$NewNextKey,
    [string]$RemoteUser = "admin",
    [string]$RemoteHost = "",
    [string]$RemotePass = "",
    [string]$SshKeyFile = "",
    [string]$RemoteDir = "/opt/hongqilink",
    [string]$ServiceName = "hongqilink",
    [switch]$Deploy,
    [string]$NodeExe = "node"
)

# 双公钥令牌轮换工具（默认只校验并打印轮换计划，不修改文件）。
# 轮换后：旧的 next 私钥提升为 current，并生成新的 next 密钥；
# 服务端会优先用 current 签发、同时给出 next 签名，因此已内嵌旧 current+next 公钥的客户端仍可验签。
# 注意：新生成的 next 公钥必须在下一次客户端构建时通过 TokenNextPubKeyFile 注入；
# 在客户端升级前，请勿再次轮换。

$ErrorActionPreference = "Stop"
$KeyDir = (Resolve-Path $KeyDir).Path
$curKey = Join-Path $KeyDir "attest-ed25519.key"
$curPub = Join-Path $KeyDir "attest-ed25519.pub"
$nextKey = Join-Path $KeyDir "attest-ed25519-next.key"
$nextPub = Join-Path $KeyDir "attest-ed25519-next.pub"
foreach ($f in @($curKey, $curPub, $nextKey, $nextPub)) {
    if (-not (Test-Path -LiteralPath $f)) { throw "缺少密钥文件: $f" }
}

$nodeScript = @'
const fs = require('fs');
const crypto = require('crypto');
const [mode, a, b] = process.argv.slice(1);
function keyFromSeedHex(hex) {
  if (!/^[0-9a-fA-F]{64}$/.test(hex.trim())) throw new Error('seed must be 64 hex chars');
  const seed = Buffer.from(hex.trim(), 'hex');
  const der = Buffer.concat([Buffer.from('302e020100300506032b657004220420', 'hex'), seed]);
  return crypto.createPrivateKey({ key: der, format: 'der', type: 'pkcs8' });
}
if (mode === 'pub-from-key') {
  const key = keyFromSeedHex(fs.readFileSync(a, 'utf8'));
  const spki = crypto.createPublicKey(key).export({ format: 'der', type: 'spki' });
  console.log(spki.subarray(spki.length - 32).toString('hex'));
} else if (mode === 'pair') {
  const seed = crypto.randomBytes(32).toString('hex');
  const key = keyFromSeedHex(seed);
  const spki = crypto.createPublicKey(key).export({ format: 'der', type: 'spki' });
  console.log(JSON.stringify({ key: seed + '\n', pub: spki.subarray(spki.length - 32).toString('hex') + '\n' }));
} else {
  throw new Error('unknown mode');
}
'@

function Get-PubFromPriv([string]$path) {
    $out = & $NodeExe -e $nodeScript "pub-from-key" $path
    if ($LASTEXITCODE -ne 0) { throw "无法解析私钥: $path" }
    return $out.Trim().ToLowerInvariant()
}

$curPrivDerived = Get-PubFromPriv $curKey
$nextPrivDerived = Get-PubFromPriv $nextKey
$curPubHex = (Get-Content -LiteralPath $curPub -Raw).Trim().ToLowerInvariant()
$nextPubHex = (Get-Content -LiteralPath $nextPub -Raw).Trim().ToLowerInvariant()
if ($curPrivDerived -ne $curPubHex) { throw "当前私钥与当前公钥不匹配: $curPub" }
if ($nextPrivDerived -ne $nextPubHex) { throw "备用私钥与备用公钥不匹配: $nextPub" }
if ($curPubHex -eq $nextPubHex) { throw "current 与 next 公钥相同，拒绝轮换" }

Write-Host "[校验通过] current = $curPubHex"
Write-Host "[校验通过] next    = $nextPubHex"
if (-not $Apply) {
    Write-Host "[dry-run] 未修改任何文件。加 -Apply 执行本地轮换；轮换后需重新构建客户端以嵌入新的 next 公钥。"
    exit 0
}

$stamp = Get-Date -Format "yyyyMMdd-HHmmss"
$backup = Join-Path $KeyDir "key-backup-$stamp"
New-Item -ItemType Directory -Path $backup | Out-Null
foreach ($f in @($curKey, $curPub, $nextKey, $nextPub)) {
    Copy-Item -LiteralPath $f -Destination (Join-Path $backup (Split-Path -Leaf $f))
}
Copy-Item -LiteralPath $curKey -Destination (Join-Path $KeyDir "attest-ed25519.prev.key")
Copy-Item -LiteralPath $curPub -Destination (Join-Path $KeyDir "attest-ed25519.prev.pub")
Move-Item -LiteralPath $nextKey -Destination $curKey -Force
Move-Item -LiteralPath $nextPub -Destination $curPub -Force

$pairJson = & $NodeExe -e $nodeScript "pair"
if ($LASTEXITCODE -ne 0) { throw "生成新的备用密钥失败" }
$pair = $pairJson | ConvertFrom-Json
[IO.File]::WriteAllText($nextKey, $pair.key, [Text.Encoding]::ASCII)
[IO.File]::WriteAllText($nextPub, $pair.pub, [Text.Encoding]::ASCII)
$newNext = $pair.pub.Trim().ToLowerInvariant()
Write-Host "[完成] 备份目录: $backup"
Write-Host "[完成] 新 current 公钥（已提升，旧版客户端已内置）: $curPubHex"
Write-Host "[完成] 新 next 公钥（必须用于下一次客户端构建）: $newNext"
Write-Host "[完成] 下一次构建参数: -TokenPubKeyFile `"$curPub`" -TokenNextPubKeyFile `"$nextPub`""

if ($Deploy) {
    if (-not $RemoteHost -or -not $RemotePass) { throw "-Deploy 需要 -RemoteHost 与 -RemotePass" }
    $remoteCmd = "echo $RemotePass | sudo -S -p '' sh -c 'cp /tmp/attest-ed25519.key /tmp/attest-ed25519.pub /tmp/attest-ed25519-next.key /tmp/attest-ed25519-next.pub $RemoteDir/ && chown root:root $RemoteDir/attest-ed25519*.key $RemoteDir/attest-ed25519*.pub && chmod 600 $RemoteDir/attest-ed25519*.key && chmod 644 $RemoteDir/attest-ed25519*.pub && systemctl restart $ServiceName && systemctl is-active $ServiceName'"
    if ($SshKeyFile) {
        $known = Join-Path $env:TEMP "known_hosts_hq"
        $opts = @("-i", $SshKeyFile, "-o", "StrictHostKeyChecking=no", "-o", "UserKnownHostsFile=$known", "-o", "BatchMode=yes")
        foreach ($f in @($curKey, $curPub, $nextKey, $nextPub)) {
            & scp @opts $f "${RemoteUser}@${RemoteHost}:/tmp/$(Split-Path -Leaf $f)" 2>&1 | Out-Null
            if ($LASTEXITCODE -ne 0) { throw "上传失败: $f" }
        }
        $out = & ssh @opts "${RemoteUser}@${RemoteHost}" $remoteCmd 2>&1
        if ($LASTEXITCODE -ne 0) { throw "远端部署或重启失败: $out" }
    } else {
        $pscp = "C:\Program Files\PuTTY\pscp.exe"
        $plink = "C:\Program Files\PuTTY\plink.exe"
        if (-not (Test-Path $pscp) -or -not (Test-Path $plink)) { throw "未找到 pscp/plink" }
        & $plink -batch -pw $RemotePass "$RemoteUser@$RemoteHost" "echo $RemotePass | sudo -S -p '' sh -c 'cd $RemoteDir && tar czf key-backup-$stamp.tgz attest-ed25519*.key attest-ed25519*.pub'" 2>&1 | Out-Null
        foreach ($f in @($curKey, $curPub, $nextKey, $nextPub)) {
            & $pscp -batch -pw $RemotePass $f "${RemoteUser}@${RemoteHost}:/tmp/$(Split-Path -Leaf $f)" 2>&1 | Out-Null
            if ($LASTEXITCODE -ne 0) { throw "上传失败: $f" }
        }
        $out = & $plink -batch -pw $RemotePass "$RemoteUser@$RemoteHost" $remoteCmd 2>&1
        if ($LASTEXITCODE -ne 0) { throw "远端部署或重启失败: $out" }
    }
    Write-Host "[部署完成] $ServiceName 已重启；请用 ping 与历史清单接口复核签名与验签。"
}