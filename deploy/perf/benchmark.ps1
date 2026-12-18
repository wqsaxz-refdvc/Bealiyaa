# ============================================================
# 智慧公安综合管理系统 · 性能压测脚本
#
# 用法（PowerShell，需后端已在 8080 运行、MySQL/Redis 可用）：
#   .\deploy\perf\benchmark.ps1                 # 全流程：造数 -> 压测 -> 输出结果
#   .\deploy\perf\benchmark.ps1 -SkipSeed       # 已有压测数据时跳过造数
#   .\deploy\perf\benchmark.ps1 -SkipExport     # 不测百万行导出（导出耗时较长）
#
# 输出：控制台打印对比表，同时写入 deploy/perf/benchmark-result.md
# 说明：所有压测数据的 create_by = 'perf'，可用 clean-perf-data.sql 清理
# ============================================================
param(
    [switch]$SkipSeed,
    [switch]$SkipExport,
    [string]$BaseUrl = 'http://127.0.0.1:8080/api',
    [string]$Username = 'admin',
    [string]$Password = '123456'
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$mysql = 'E:\MySQL\MySQL Server 8.0\bin\mysql.exe'
$localYml = Join-Path $root 'backend\smart-police-admin\src\main\resources\application-local.yml'

# 数据库密码从本地配置读取，不写在命令行、不打印
$null = (Get-Content $localYml -Raw) -match '(?m)^\s*password:\s*(.+)$'
$env:MYSQL_PWD = $Matches[1].Trim()

function Invoke-Sql([string]$sql) {
    & $mysql --user=root --host=127.0.0.1 --port=3306 --protocol=TCP --default-character-set=utf8mb4 --database=smart_police --execute=$sql
}

function Get-Token {
    $body = @{ username = $Username; password = $Password } | ConvertTo-Json
    $resp = Invoke-RestMethod -Method Post -Uri "$BaseUrl/auth/login" -ContentType 'application/json; charset=utf-8' -Body $body
    if ($resp.code -ne 200) { throw "登录失败: $($resp.message)" }
    return $resp.data.accessToken
}

# 测量单次 GET 的耗时（毫秒），可重复取平均
function Measure-Get([string]$path, [hashtable]$headers, [int]$times = 3) {
    $total = 0
    for ($i = 0; $i -lt $times; $i++) {
        $sw = [System.Diagnostics.Stopwatch]::StartNew()
        $null = Invoke-WebRequest -Uri "$BaseUrl$path" -Headers $headers -UseBasicParsing -TimeoutSec 300
        $sw.Stop()
        $total += $sw.ElapsedMilliseconds
    }
    return [math]::Round($total / $times, 1)
}

$rows = New-Object System.Collections.ArrayList
function Add-Row([string]$name, [string]$detail, [string]$value) {
    [void]$rows.Add([pscustomobject]@{ Item = $name; Detail = $detail; Result = $value })
    Write-Output ("{0,-22} {1,-46} {2}" -f $name, $detail, $value)
}

# ------------------------------------------------------------
# 1. 造数
# ------------------------------------------------------------
if (-not $SkipSeed) {
    Write-Output '== 1. 生成压测数据（约 150 万行，耗时数分钟） =='
    $seedSql = Join-Path $PSScriptRoot 'seed-perf-data.sql'
    & $mysql --user=root --host=127.0.0.1 --port=3306 --protocol=TCP --default-character-set=utf8mb4 --database=smart_police --execute="source $seedSql"
    if ($LASTEXITCODE -ne 0) { throw '压测数据生成失败' }
}

$count = (Invoke-Sql "SELECT COUNT(*) FROM biz_alarm WHERE create_by='perf'" | Select-Object -Last 1).Trim()
Add-Row '数据规模' 'biz_alarm 中压测数据行数' $count

# ------------------------------------------------------------
# 2. 登录
# ------------------------------------------------------------
$token = Get-Token
$headers = @{ Authorization = "Bearer $token" }

# ------------------------------------------------------------
# 3. offset 分页 vs 游标分页
# ------------------------------------------------------------
Write-Output ''
Write-Output '== 2. 深分页：offset 与游标对比（每页 200 条） =='
Add-Row 'offset 第 1 页' 'GET /alarms?pageNum=1&pageSize=200' ("{0} ms" -f (Measure-Get '/alarms?pageNum=1&pageSize=200' $headers))
Add-Row 'offset 第 1000 页' '跳过 20 万行' ("{0} ms" -f (Measure-Get '/alarms?pageNum=1000&pageSize=200' $headers))
Add-Row 'offset 第 5000 页' '跳过 100 万行' ("{0} ms" -f (Measure-Get '/alarms?pageNum=5000&pageSize=200' $headers))

# 游标分页：连续翻 20 页，观察每页耗时是否随深度增长
$cursorTimes = @()
$lastTime = $null
$lastId = $null
for ($i = 0; $i -lt 20; $i++) {
    # 游标接口单页上限 100（AlarmCursorQuery 上有 @Max(100)）
    $path = '/alarms/cursor?size=100'
    if ($lastTime) { $path += "&lastTime=$([uri]::EscapeDataString($lastTime))&lastId=$lastId" }
    $sw = [System.Diagnostics.Stopwatch]::StartNew()
    $resp = Invoke-RestMethod -Uri "$BaseUrl$path" -Headers $headers -TimeoutSec 120
    $sw.Stop()
    $cursorTimes += $sw.ElapsedMilliseconds
    $lastTime = $resp.data.nextLastTime
    $lastId = $resp.data.nextLastId
    if (-not $resp.data.hasNext) { break }
}
$avg = [math]::Round(($cursorTimes | Measure-Object -Average).Average, 1)
$max = ($cursorTimes | Measure-Object -Maximum).Maximum
Add-Row '游标分页' "连续 $($cursorTimes.Count) 页，平均 / 最慢" ("{0} ms / {1} ms" -f $avg, $max)

# ------------------------------------------------------------
# 4. 统计缓存命中前后
# ------------------------------------------------------------
Write-Output ''
Write-Output '== 3. 驾驶舱缓存命中前后 =='
$null = Invoke-RestMethod -Method Post -Uri "$BaseUrl/dashboard/refresh" -Headers $headers
$first = Measure-Get '/dashboard/overview' $headers 1
$second = Measure-Get '/dashboard/overview' $headers 3
Add-Row '驾驶舱首次（回源）' '清缓存后第一次请求' ("{0} ms" -f $first)
Add-Row '驾驶舱二次（命中）' '缓存命中，3 次平均' ("{0} ms" -f $second)

# ------------------------------------------------------------
# 5. 索引对照（数据库侧）
# ------------------------------------------------------------
Write-Output ''
Write-Output '== 4. 索引对照：带索引 vs 忽略索引 =='
$sqlWithIndex = 'SELECT id, code, alarm_time FROM biz_alarm WHERE alarm_time < NOW() ORDER BY alarm_time DESC LIMIT 200000, 20'
$sqlNoIndex = 'SELECT id, code, alarm_time FROM biz_alarm IGNORE INDEX (idx_alarm_time) WHERE alarm_time < NOW() ORDER BY alarm_time DESC LIMIT 200000, 20'
foreach ($pair in @(@('走 idx_alarm_time', $sqlWithIndex), @('IGNORE INDEX', $sqlNoIndex))) {
    $sw = [System.Diagnostics.Stopwatch]::StartNew()
    $null = Invoke-Sql $pair[1]
    $sw.Stop()
    Add-Row '深分页 SQL' $pair[0] ("{0} ms" -f $sw.ElapsedMilliseconds)
}

# ------------------------------------------------------------
# 6. 百万行导出
# ------------------------------------------------------------
if (-not $SkipExport) {
    Write-Output ''
    Write-Output '== 5. 百万行流式导出（耗时较长） =='
    $benchDir = Join-Path $root '.bench'
    if (-not (Test-Path $benchDir)) { New-Item -ItemType Directory -Path $benchDir | Out-Null }
    $file = Join-Path $benchDir 'alarm-export.xlsx'
    $sw = [System.Diagnostics.Stopwatch]::StartNew()
    Invoke-WebRequest -Uri "$BaseUrl/alarms/export" -Headers $headers -OutFile $file -TimeoutSec 3600
    $sw.Stop()
    $sizeMb = [math]::Round((Get-Item $file).Length / 1MB, 1)
    Add-Row '警情导出' '100 万行流式导出' ("{0} ms，文件 {1} MB" -f $sw.ElapsedMilliseconds, $sizeMb)
}

# ------------------------------------------------------------
# 7. 输出结果
# ------------------------------------------------------------
$outFile = Join-Path $PSScriptRoot 'benchmark-result.md'
$md = @('# 性能压测结果', '', "生成时间：$(Get-Date -Format 'yyyy-MM-dd HH:mm:ss')", '', '| 项目 | 说明 | 结果 |', '|---|---|---|')
foreach ($r in $rows) { $md += "| $($r.Item) | $($r.Detail) | $($r.Result) |" }
$md | Set-Content -Path $outFile -Encoding UTF8
Write-Output ''
Write-Output "结果已写入 $outFile"
