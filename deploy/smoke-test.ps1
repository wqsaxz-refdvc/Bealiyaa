param(
    [switch]$SkipCleanup,
    [int]$LoginWindowSeconds = 62
)

$ErrorActionPreference = 'Stop'
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
$OutputEncoding = [System.Text.Encoding]::UTF8

$BaseUrl = 'http://127.0.0.1:8080/api'
$RepoRoot = Split-Path -Parent $PSScriptRoot
$YmlPath = Join-Path $RepoRoot 'backend\smart-police-admin\src\main\resources\application-local.yml'
$MysqlExe = 'E:\MySQL\MySQL Server 8.0\bin\mysql.exe'
$RedisCli = 'E:\smart_police_system\.devtools\redis\redis-cli.exe'
$RunTag = Get-Date -Format 'HHmmss'
$WorkDir = Join-Path $env:TEMP ('smart-police-smoke-' + (Get-Date -Format 'yyyyMMddHHmmss'))
New-Item -ItemType Directory -Path $WorkDir -Force | Out-Null

$script:Results = New-Object System.Collections.ArrayList
$script:T = @{}
$script:D = @{}
$script:LastLoginAt = [datetime]::MinValue
$script:Cleanup = @{
    Alarms = New-Object System.Collections.ArrayList
    Items = New-Object System.Collections.ArrayList
    Cases = New-Object System.Collections.ArrayList
    Persons = New-Object System.Collections.ArrayList
    Places = New-Object System.Collections.ArrayList
    Rules = New-Object System.Collections.ArrayList
    Users = New-Object System.Collections.ArrayList
    Roles = New-Object System.Collections.ArrayList
    Menus = New-Object System.Collections.ArrayList
    DictItems = New-Object System.Collections.ArrayList
    DictTypes = New-Object System.Collections.ArrayList
    Depts = New-Object System.Collections.ArrayList
    WarnRecords = New-Object System.Collections.ArrayList
    Shares = New-Object System.Collections.ArrayList
}

# ============================ 通用工具 ============================
function Add-Result {
    param([string]$No, [string]$Name, [string]$Status, [string]$Evidence)
    [void]$script:Results.Add([pscustomobject]@{ No = $No; Name = $Name; Status = $Status; Evidence = $Evidence })
    $color = switch ($Status) { '通过' { 'Green' } '失败' { 'Red' } default { 'Yellow' } }
    Write-Host ("[{0}] {1} {2} :: {3}" -f $Status, $No, $Name, $Evidence) -ForegroundColor $color
}
function Expect {
    param([string]$No, [string]$Name, [bool]$Condition, [string]$Evidence, [string]$Blocked)
    if ($Blocked) { Add-Result $No $Name '阻塞' $Blocked }
    elseif ($Condition) { Add-Result $No $Name '通过' $Evidence }
    else { Add-Result $No $Name '失败' $Evidence }
}
function Track {
    param([string]$Kind, $Id)
    if ($null -ne $Id -and "$Id" -ne '') { [void]$script:Cleanup[$Kind].Add([long]$Id) }
}
function Enc([string]$s) { return [uri]::EscapeDataString($s) }
function Short($r) {
    if ($null -eq $r) { return '无响应' }
    $code = if ($r.Body -and $r.Body.PSObject.Properties['code']) { $r.Body.code } else { '-' }
    $msg = if ($r.Body -and $r.Body.PSObject.Properties['message']) { $r.Body.message } else { (($r.Raw + '')).Substring(0, [Math]::Min(80, ($r.Raw + '').Length)) }
    return ("HTTP {0} code={1} msg={2}" -f $r.Status, $code, $msg)
}
function ItemIds($page) {
    if ($null -eq $page -or $null -eq $page.records) { return @() }
    return @($page.records | ForEach-Object { [long]$_.id })
}
function Has-Id($page, $id) { return ((ItemIds $page) -contains [long]$id) }

function Invoke-Api {
    param(
        [string]$Method = 'GET',
        [string]$Path,
        [string]$Token,
        $Body,
        [string]$OutFile,
        [int]$TimeoutSec = 30
    )
    $headers = @{}
    if ($Token) { $headers['Authorization'] = "Bearer $Token" }
    $uri = $BaseUrl + $Path
    $params = @{ Method = $Method; Uri = $uri; Headers = $headers; UseBasicParsing = $true; TimeoutSec = $TimeoutSec }
    if ($PSBoundParameters.ContainsKey('Body') -and $null -ne $Body) {
        if ($Body -is [string]) { $bytes = [System.Text.Encoding]::UTF8.GetBytes($Body) }
        else { $bytes = [System.Text.Encoding]::UTF8.GetBytes((ConvertTo-Json -InputObject $Body -Depth 10 -Compress)) }
        $params['Body'] = $bytes
        $params['ContentType'] = 'application/json; charset=utf-8'
    }
    $status = 0; $content = ''; $ctype = ''
    try {
        $resp = Invoke-WebRequest @params
        $status = [int]$resp.StatusCode
        if ($resp.Headers -and $resp.Headers['Content-Type']) { $ctype = [string]$resp.Headers['Content-Type'] }
        if ($resp.RawContentStream) {
            $allBytes = $resp.RawContentStream.ToArray()
            if ($OutFile) { [System.IO.File]::WriteAllBytes($OutFile, $allBytes) }
            else { $content = [System.Text.Encoding]::UTF8.GetString($allBytes) }
        } elseif (-not $OutFile) { $content = [string]$resp.Content }
    } catch {
        $ex = $_.Exception
        if ($ex.Response -ne $null) {
            try { $status = [int]$ex.Response.StatusCode } catch { $status = 0 }
            try {
                $stream = $ex.Response.GetResponseStream()
                if ($stream) {
                    $ms = New-Object System.IO.MemoryStream
                    $stream.CopyTo($ms)
                    $content = [System.Text.Encoding]::UTF8.GetString($ms.ToArray())
                }
            } catch { $content = '' }
            if (-not $content) { $content = $ex.Message }
        } else { throw }
    }
    $json = $null
    if ($content -and $content.TrimStart().StartsWith('{')) {
        try { $json = $content | ConvertFrom-Json } catch { }
    }
    return [pscustomobject]@{ Status = $status; Body = $json; Raw = $content; ContentType = $ctype }
}

function Wait-LoginWindow {
    if ($script:LastLoginAt -eq [datetime]::MinValue) { return }
    $elapsed = ((Get-Date) - $script:LastLoginAt).TotalSeconds
    if ($elapsed -lt $LoginWindowSeconds) {
        $sleep = [int][Math]::Ceiling($LoginWindowSeconds - $elapsed) + 1
        Write-Host ("等待登录限流窗口重置 {0}s ..." -f $sleep) -ForegroundColor DarkYellow
        Start-Sleep -Seconds $sleep
    }
}
function Login {
    param([string]$User, [string]$Pass)
    $script:LastLoginAt = Get-Date
    return Invoke-Api -Method POST -Path '/auth/login' -Body @{ username = $User; password = $Pass }
}
function Get-Token {
    param([string]$User, [string]$Pass)
    $r = Login -User $User -Pass $Pass
    if ($r.Status -eq 429) { Wait-LoginWindow; $r = Login -User $User -Pass $Pass }
    if ($r.Status -ne 200) { throw ("登录失败 {0}: {1}" -f $User, (Short $r)) }
    return $r.Body.data
}

# ---------- MySQL（核对 + 测试数据 SQL 清理） ----------
function Init-Db {
    $line = Select-String -Path $YmlPath -Pattern '^\s+password:\s*(\S+)' | Select-Object -First 1
    $env:MYSQL_PWD = $line.Matches[0].Groups[1].Value.Trim('"').Trim("'")
    $hm = Select-String -Path $YmlPath -Pattern '^\s+hmac-key:\s*(\S+)' | Select-Object -First 1
    $script:HmacKey = $hm.Matches[0].Groups[1].Value.Trim('"').Trim("'")
}
function DbScalar {
    param([string]$Sql)
    $out = & $MysqlExe --user=root --host=127.0.0.1 --port=3306 --protocol=TCP --default-character-set=utf8mb4 --database=smart_police --batch --skip-column-names --execute=$Sql 2>&1
    if ($LASTEXITCODE -ne 0) { throw ("MySQL 失败: " + ($out | Out-String)) }
    return (($out | Out-String).Trim())
}
function DbExec {
    param([string]$Sql)
    $out = & $MysqlExe --user=root --host=127.0.0.1 --port=3306 --protocol=TCP --default-character-set=utf8mb4 --database=smart_police --execute=$Sql 2>&1
    if ($LASTEXITCODE -ne 0) { throw ("MySQL 失败: " + ($out | Out-String)) }
}

# ---------- Redis（只读） ----------
function Redis-Lines {
    param([string[]]$Args2)
    $out = & $RedisCli -h 127.0.0.1 -p 6379 @Args2 2>&1
    return @($out | ForEach-Object { ([string]$_).Trim() } | Where-Object { $_ -ne '' })
}

# ---------- xlsx 读写（不依赖 EasyExcel / Excel） ----------
Add-Type -AssemblyName System.IO.Compression
Add-Type -AssemblyName System.IO.Compression.FileSystem
function Xml-Esc([string]$s) { return $s.Replace('&', '&amp;').Replace('<', '&lt;').Replace('>', '&gt;') }
function New-Xlsx {
    param([string]$Path, [object[]]$Rows)
    if (Test-Path $Path) { [System.IO.File]::Delete($Path) }
    $utf8 = New-Object System.Text.UTF8Encoding($false)
    $strings = New-Object System.Collections.ArrayList
    $index = @{}
    $sheet = New-Object System.Text.StringBuilder
    [void]$sheet.Append('<?xml version="1.0" encoding="UTF-8" standalone="yes"?><worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>')
    for ($r = 0; $r -lt $Rows.Count; $r++) {
        $rowNum = $r + 1
        [void]$sheet.Append("<row r=""$rowNum"">")
        $row = @($Rows[$r])
        for ($c = 0; $c -lt $row.Count; $c++) {
            $col = [char](65 + $c)
            $val = [string]$row[$c]
            if (-not $index.ContainsKey($val)) { $index[$val] = $strings.Count; [void]$strings.Add($val) }
            [void]$sheet.Append("<c r=""$col$rowNum"" t=""s""><v>$($index[$val])</v></c>")
        }
        [void]$sheet.Append('</row>')
    }
    [void]$sheet.Append('</sheetData></worksheet>')
    $ss = New-Object System.Text.StringBuilder
    [void]$ss.Append('<?xml version="1.0" encoding="UTF-8" standalone="yes"?><sst xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" count="' + $strings.Count + '" uniqueCount="' + $strings.Count + '">')
    foreach ($s in $strings) { [void]$ss.Append('<si><t xml:space="preserve">' + (Xml-Esc $s) + '</t></si>') }
    [void]$ss.Append('</sst>')
    $entries = [ordered]@{
        '[Content_Types].xml' = '<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/><Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/><Override PartName="/xl/sharedStrings.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sharedStrings+xml"/></Types>'
        '_rels/.rels' = '<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>'
        'xl/workbook.xml' = '<?xml version="1.0" encoding="UTF-8" standalone="yes"?><workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets><sheet name="Sheet1" sheetId="1" r:id="rId1"/></sheets></workbook>'
        'xl/_rels/workbook.xml.rels' = '<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/><Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/sharedStrings" Target="sharedStrings.xml"/></Relationships>'
        'xl/sharedStrings.xml' = $ss.ToString()
        'xl/worksheets/sheet1.xml' = $sheet.ToString()
    }
    $zip = [System.IO.Compression.ZipFile]::Open($Path, [System.IO.Compression.ZipArchiveMode]::Create)
    try {
        foreach ($k in $entries.Keys) {
            $e = $zip.CreateEntry($k)
            $s = $e.Open()
            $b = $utf8.GetBytes($entries[$k])
            $s.Write($b, 0, $b.Length)
            $s.Dispose()
        }
    } finally { $zip.Dispose() }
}
function Get-XlsxSharedStrings {
    param([string]$Path)
    $zip = [System.IO.Compression.ZipFile]::OpenRead($Path)
    try {
        $sb = New-Object System.Text.StringBuilder
        foreach ($entry in $zip.Entries) {
            if ($entry.FullName -eq 'xl/sharedStrings.xml' -or $entry.FullName -like 'xl/worksheets/sheet*.xml') {
                $s = $entry.Open()
                $sr = New-Object System.IO.StreamReader($s, [System.Text.Encoding]::UTF8)
                [void]$sb.Append($sr.ReadToEnd())
                $sr.Dispose()
            }
        }
        return $sb.ToString()
    } finally { $zip.Dispose() }
}
function Upload-File {
    param([string]$Path, [string]$Token, [string]$FilePath)
    $f = $FilePath.Replace('\', '/')
    $out = & curl.exe -s -w "__HTTP__%{http_code}" -X POST -H "Authorization: Bearer $Token" -F "file=@$f;type=application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" ($BaseUrl + $Path) 2>&1
    $text = ($out | Out-String)
    $idx = $text.LastIndexOf('__HTTP__')
    if ($idx -lt 0) { throw ("上传失败(无响应): " + $text) }
    $status = [int]$text.Substring($idx + 8).Trim()
    $bodyText = $text.Substring(0, $idx).Trim()
    $json = $null
    try { $json = $bodyText | ConvertFrom-Json } catch { }
    return [pscustomobject]@{ Status = $status; Body = $json; Raw = $bodyText }
}
function Get-HmacHex {
    param([string]$Plain, [string]$Key)
    $h = New-Object System.Security.Cryptography.HMACSHA256
    $h.Key = [System.Text.Encoding]::UTF8.GetBytes($Key)
    $bytes = $h.ComputeHash([System.Text.Encoding]::UTF8.GetBytes($Plain.Trim()))
    return ([System.BitConverter]::ToString($bytes) -replace '-', '').ToLowerInvariant()
}

$Titles = @{}
$Titles.alarmLink = '联调测试-警情关联场所'
$Titles.alarmFlow = '联调测试-警情处置流转'
$Titles.alarmDirect = '联调测试-警情直接结案'
$Titles.alarmCursorPrefix = '联调测试-游标-'
$Titles.alarmExport = '联调测试-警情导出验证'
$Titles.alarmExportEdited = '联调测试-警情导出验证-改'
$Titles.alarmOfficer = '联调测试-民警自建警情'
$Titles.alarmUnhandled = '联调测试-未承办警情'
$Titles.alarmWest = '联调测试-城西警情'
$Titles.alarmShare = '联调测试-共享警情'
$Titles.alarmRepeat = '联调测试-重复提交警情'
$Titles.alarmWarnPrefix = '联调测试-预警警情-'
$Titles.alarmWarnAddrX = '联调测试-预警地址X'

$now = Get-Date
$nowStr = $now.ToString('yyyy-MM-dd HH:mm:ss')
$filingStr = $now.AddHours(-1).ToString('yyyy-MM-dd HH:mm:ss')

# 每轮唯一（避免唯一索引冲突）
$baseNum = [int]($now.ToString('HHmmss'))
$id1 = '21010219900101' + (($baseNum + 0) % 1000).ToString('000') + '4'
$id2 = '21010219900202' + (($baseNum + 1) % 1000).ToString('000') + '6'
$id3 = '21010219900303' + (($baseNum + 2) % 1000).ToString('000') + '8'
$ph1 = '139' + (10000000 + (($baseNum * 13 + 1) % 90000000)).ToString()
$ph2 = '138' + (10000000 + (($baseNum * 17 + 2) % 90000000)).ToString()
$ph3 = '137' + (10000000 + (($baseNum * 19 + 3) % 90000000)).ToString()
$alarmPhone = '136' + (10000000 + (($baseNum * 23 + 4) % 90000000)).ToString()
$id1Mask = $id1.Substring(0, 6) + '********' + $id1.Substring($id1.Length - 4)
$ph1Mask = $ph1.Substring(0, 3) + '****' + $ph1.Substring($ph1.Length - 4)
$alarmPhoneMask = $alarmPhone.Substring(0, 3) + '****' + $alarmPhone.Substring($alarmPhone.Length - 4)

function Cleanup-All {
    if ($SkipCleanup) { Write-Host '跳过清理 (-SkipCleanup)' -ForegroundColor Yellow; return }
    Write-Host '=== 清理测试数据 ===' -ForegroundColor Cyan
    $admin = $script:T['admin']
    if (-not $admin) { Write-Host '无 admin 令牌，跳过接口清理（仅执行 SQL 清理）' -ForegroundColor Yellow }
    else {
        $delOrder = @(
            @{ Kind = 'Alarms'; Path = '/alarms/{0}' },
            @{ Kind = 'Items'; Path = '/items/{0}' },
            @{ Kind = 'Cases'; Path = '/cases/{0}' },
            @{ Kind = 'Persons'; Path = '/persons/{0}' },
            @{ Kind = 'Places'; Path = '/places/{0}' },
            @{ Kind = 'Rules'; Path = '/warnings/rules/{0}' },
            @{ Kind = 'Users'; Path = '/system/users/{0}' },
            @{ Kind = 'Roles'; Path = '/system/roles/{0}' },
            @{ Kind = 'Menus'; Path = '/system/menus/{0}' }
        )
        foreach ($step in $delOrder) {
            $ids = @($script:Cleanup[$step.Kind] | Select-Object -Unique)
            foreach ($id in $ids) {
                $r = Invoke-Api -Method DELETE -Path ($step.Path -f $id) -Token $admin
                if ($r.Status -ne 200) { Write-Host ("  清理 {0}#{1}: {2}" -f $step.Kind, $id, (Short $r)) -ForegroundColor DarkYellow }
            }
        }
        foreach ($id in @($script:Cleanup.DictItems | Select-Object -Unique)) {
            $r = Invoke-Api -Method DELETE -Path ("/system/dict/items/{0}" -f $id) -Token $admin
            if ($r.Status -ne 200) { Write-Host ("  清理 DictItem#{0}: {1}" -f $id, (Short $r)) -ForegroundColor DarkYellow }
        }
        foreach ($id in @($script:Cleanup.DictTypes | Select-Object -Unique)) {
            $r = Invoke-Api -Method DELETE -Path ("/system/dict/types/{0}" -f $id) -Token $admin
            if ($r.Status -ne 200) { Write-Host ("  清理 DictType#{0}: {1}" -f $id, (Short $r)) -ForegroundColor DarkYellow }
        }
        $deptIds = @($script:Cleanup.Depts)
        [array]::Reverse($deptIds)
        foreach ($id in @($deptIds | Select-Object -Unique)) {
            $r = Invoke-Api -Method DELETE -Path ("/system/depts/{0}" -f $id) -Token $admin
            if ($r.Status -ne 200) { Write-Host ("  清理 Dept#{0}: {1}" -f $id, (Short $r)) -ForegroundColor DarkYellow }
        }
    }
    $wr = @($script:Cleanup.WarnRecords | Select-Object -Unique)
    if ($wr.Count -gt 0) {
        $in = ($wr -join ',')
        try { DbExec ("DELETE FROM warn_handle_log WHERE record_id IN ($in); DELETE FROM warn_record WHERE id IN ($in)") } catch { Write-Host ("  清理预警记录失败: " + $_.Exception.Message) -ForegroundColor DarkYellow }
    }
    $sh = @($script:Cleanup.Shares | Select-Object -Unique)
    if ($sh.Count -gt 0) {
        $in = ($sh -join ',')
        try { DbExec ("DELETE FROM biz_share_record WHERE id IN ($in)") } catch { Write-Host ("  清理共享记录失败: " + $_.Exception.Message) -ForegroundColor DarkYellow }
    }
    Write-Host '清理完成（操作/登录日志作为审计证据保留）' -ForegroundColor Green
}

try {
# ======================================================================
# 0. 初始化
# ======================================================================
Write-Host '=== 0. 初始化 ===' -ForegroundColor Cyan
Init-Db
$adminLogin = Get-Token 'admin' '123456'
$script:T['admin'] = $adminLogin.accessToken
$adminRefresh = $adminLogin.refreshToken
Expect '1.1' '登录成功返回 accessToken + refreshToken' ($adminLogin.accessToken.Length -gt 20 -and $adminRefresh.Length -gt 20) ("登录 admin: HTTP 200, tokenType=$($adminLogin.tokenType), expiresIn=$($adminLogin.expiresIn), accessToken/refreshToken=***")

# 预置：城东派出所（dept 2）下级部门 + 该部门场所，在 cd_director 登录前创建，使其「本部门及以下」范围包含该下级部门
$deptChildBody = @{ parentId = 2; code = "LT_CHILD_$RunTag"; name = '联调测试-下级部门'; leader = '测试'; phone = '024-00000000'; sortOrder = 99; status = '0'; shareable = 1 }
$rDeptChild = Invoke-Api -Method POST -Path '/system/depts' -Token $script:T['admin'] -Body $deptChildBody
$D_child = if ($rDeptChild.Status -eq 200) { [long]$rDeptChild.Body.data } else { $null }
Track 'Depts' $D_child
Write-Host ("预置下级部门 id={0} ({1})" -f $D_child, (Short $rDeptChild))
$pChildId = $null
if ($D_child) {
    $rPc = Invoke-Api -Method POST -Path '/places' -Token $script:T['admin'] -Body @{ name = '联调测试-下级部门场所'; placeType = 'OTHER'; address = '联调测试-下级部门地址'; riskLevel = 'LOW'; isKey = 0; deptId = $D_child }
    if ($rPc.Status -eq 200) { $pChildId = [long]$rPc.Body.data }
    Track 'Places' $pChildId
    Write-Host ("预置下级部门场所 id={0} ({1})" -f $pChildId, (Short $rPc))
}

$script:T['cd_director'] = (Get-Token 'cd_director' '123456').accessToken
$script:T['officer01'] = (Get-Token 'officer01' '123456').accessToken
$script:T['officer02'] = (Get-Token 'officer02' '123456').accessToken
$script:T['cx_director'] = (Get-Token 'cx_director' '123456').accessToken
$script:T['analyst01'] = (Get-Token 'analyst01' '123456').accessToken
$script:T['auditor01'] = (Get-Token 'auditor01' '123456').accessToken
Add-Result '1.1b' '其余测试账号登录' '通过' 'cd_director/officer01/officer02/cx_director/analyst01/auditor01 登录均 200'

# ======================================================================
# 1. 认证
# ======================================================================
Write-Host '=== 1. 认证 ===' -ForegroundColor Cyan
$r = Invoke-Api -Path '/auth/info' -Token $script:T['admin']
$permCount = if ($r.Status -eq 200 -and $r.Body.data.permissions) { @($r.Body.data.permissions).Count } else { -1 }
$hasAllPerm = if ($r.Status -eq 200) { (@($r.Body.data.permissions) -contains '*:*:*') } else { $false }
Expect '1.5' '/auth/info 返回用户信息与权限标识' ($r.Status -eq 200 -and $permCount -gt 0 -and @($r.Body.data.roles).Count -gt 0) ("HTTP 200, user=$($r.Body.data.user.username), roles=$(@($r.Body.data.roles) -join ','), permissions=$permCount, 含通配权限=$hasAllPerm")

$r = Invoke-Api -Path '/auth/routers' -Token $script:T['admin']
$routerCount = if ($r.Status -eq 200 -and $r.Body.data) { @($r.Body.data).Count } else { -1 }
Expect '1.6' '/auth/routers 返回动态路由' ($r.Status -eq 200 -and $routerCount -gt 0) ("HTTP 200, 顶级路由数=$routerCount")

$r = Invoke-Api -Path '/auth/routers' -Token $script:T['officer01']
$offRouterCount = if ($r.Status -eq 200 -and $r.Body.data) { @($r.Body.data).Count } else { -1 }
Expect '1.6b' 'officer01 路由按权限裁剪' ($r.Status -eq 200 -and $offRouterCount -gt 0 -and $offRouterCount -lt $routerCount) ("admin=$routerCount 条, officer01=$offRouterCount 条")

$r = Invoke-Api -Method POST -Path '/auth/refresh' -Body @{ refreshToken = $adminRefresh }
$newTokens = if ($r.Status -eq 200) { $r.Body.data } else { $null }
$refreshOk = ($r.Status -eq 200 -and $newTokens.accessToken -and $newTokens.refreshToken -and $newTokens.refreshToken -ne $adminRefresh)
$rOld = Invoke-Api -Method POST -Path '/auth/refresh' -Body @{ refreshToken = $adminRefresh }
$rNewInfo = if ($newTokens) { Invoke-Api -Path '/auth/info' -Token $newTokens.accessToken } else { $null }
Expect '1.4' '刷新令牌：签发新令牌且旧刷新令牌失效' ($refreshOk -and $rOld.Status -eq 401 -and $rNewInfo.Status -eq 200) ("refresh 首次=$(Short $r); 旧 refreshToken 复用=$(Short $rOld); 新 accessToken 调 /auth/info HTTP $($rNewInfo.Status)")
if ($newTokens -and $newTokens.accessToken) {
    $script:T['admin'] = $newTokens.accessToken
    $adminRefresh = $newTokens.refreshToken
}
$r = Invoke-Api -Method POST -Path '/auth/refresh' -Body @{ refreshToken = $script:T['cd_director'] }
Expect '1.4b' '使用 accessToken 冒充 refreshToken 刷新应被拒' ($r.Status -eq 401) (Short $r)

# ======================================================================
# 2. 系统管理
# ======================================================================
Write-Host '=== 2. 系统管理 ===' -ForegroundColor Cyan
$admin = $script:T['admin']

# 2.1 用户
$rList = Invoke-Api -Path '/system/users?pageNum=1&pageSize=5' -Token $admin
$rOpt = Invoke-Api -Path '/system/users/options' -Token $admin
$tempUser = "lt_audit_$RunTag"
$tempPass = 'LtTest123456'
$tempPassReset = 'LtReset123456'
$rCreate = Invoke-Api -Method POST -Path '/system/users' -Token $admin -Body @{ deptId = 4; username = $tempUser; password = $tempPass; nickName = '联调测试-审批员'; policeNo = 'LT001'; phone = '13500000001'; sex = '1'; status = '0'; remark = '联调测试账号'; roleIds = @(5) }
$TempUserId = if ($rCreate.Status -eq 200) { [long]$rCreate.Body.data } else { $null }
Track 'Users' $TempUserId
$rDetail = if ($TempUserId) { Invoke-Api -Path ("/system/users/{0}" -f $TempUserId) -Token $admin } else { $null }
$rUpd = if ($TempUserId) { Invoke-Api -Method PUT -Path ("/system/users/{0}" -f $TempUserId) -Token $admin -Body @{ deptId = 4; nickName = '联调测试-审批员改'; policeNo = 'LT001'; phone = '13500000001'; sex = '1'; status = '0'; remark = '联调测试账号'; roleIds = @(5) } } else { $null }
$rPwd = if ($TempUserId) { Invoke-Api -Method PUT -Path ("/system/users/{0}/password/reset" -f $TempUserId) -Token $admin -Body @{ password = $tempPassReset } } else { $null }
Expect '2.1' '用户 CRUD（分页/下拉/详情/新增/修改/重置密码）' ($rList.Status -eq 200 -and $rOpt.Status -eq 200 -and $TempUserId -and $rDetail.Status -eq 200 -and $rDetail.Body.data.username -eq $tempUser -and $rUpd.Status -eq 200 -and $rPwd.Status -eq 200) ("list=HTTP $($rList.Status) total=$($rList.Body.data.total); options=HTTP $($rOpt.Status) n=$(@($rOpt.Body.data).Count); create id=$TempUserId; detail=HTTP $($rDetail.Status); update=HTTP $($rUpd.Status); resetPwd=HTTP $($rPwd.Status)")

# 2.2 角色
$roleCode = "lt_role_$RunTag"
$rRoleC = Invoke-Api -Method POST -Path '/system/roles' -Token $admin -Body @{ code = $roleCode; name = '联调测试-角色'; dataScope = '2'; sortOrder = 99; status = '0'; remark = '联调测试'; menuIds = @(1000, 100, 110, 111); deptIds = @() }
$TempRoleId = if ($rRoleC.Status -eq 200) { [long]$rRoleC.Body.data } else { $null }
Track 'Roles' $TempRoleId
$rRoleD = if ($TempRoleId) { Invoke-Api -Path ("/system/roles/{0}" -f $TempRoleId) -Token $admin } else { $null }
$rRoleM = if ($TempRoleId) { Invoke-Api -Path ("/system/roles/{0}/menu-ids" -f $TempRoleId) -Token $admin } else { $null }
$rRoleU = if ($TempRoleId) { Invoke-Api -Method PUT -Path ("/system/roles/{0}" -f $TempRoleId) -Token $admin -Body @{ code = $roleCode; name = '联调测试-角色改'; dataScope = '2'; sortOrder = 99; status = '0'; remark = '联调测试'; menuIds = @(1000, 100, 110, 111); deptIds = @() } } else { $null }
$roleMenuCnt = if ($rRoleM -and $rRoleM.Body) { @($rRoleM.Body.data).Count } else { -1 }
Expect '2.2' '角色 CRUD（新增/详情/菜单授权/修改）' ($TempRoleId -and $rRoleD.Status -eq 200 -and $rRoleM.Status -eq 200 -and $roleMenuCnt -eq 4 -and $rRoleU.Status -eq 200) ("create id=$TempRoleId ($(if($rRoleC.Body){$rRoleC.Body.message}else{''})); detail=HTTP $(if($rRoleD){$rRoleD.Status}else{'-'}); menu-ids 数量=$roleMenuCnt; update=HTTP $(if($rRoleU){$rRoleU.Status}else{'-'})")

# 2.3 菜单
$rMenuTree = Invoke-Api -Path '/system/menus/tree' -Token $admin
$rMenuC = Invoke-Api -Method POST -Path '/system/menus' -Token $admin -Body @{ parentId = 0; name = '联调测试-菜单'; sortOrder = 99; menuType = 'M'; path = "/lt-$RunTag"; component = ''; visible = '0'; icon = 'List'; perms = ''; status = '0'; remark = '联调测试' }
$TempMenuId = if ($rMenuC.Status -eq 200) { [long]$rMenuC.Body.data } else { $null }
Track 'Menus' $TempMenuId
$rMenuU = if ($TempMenuId) { Invoke-Api -Method PUT -Path ("/system/menus/{0}" -f $TempMenuId) -Token $admin -Body @{ parentId = 0; name = '联调测试-菜单改'; sortOrder = 99; menuType = 'M'; path = "/lt-$RunTag"; component = ''; visible = '0'; icon = 'List'; perms = ''; status = '0'; remark = '联调测试' } } else { $null }
Expect '2.3' '菜单（树查询/新增/修改）' ($rMenuTree.Status -eq 200 -and @($rMenuTree.Body.data).Count -gt 0 -and $TempMenuId -and $rMenuU.Status -eq 200) ("tree=HTTP $($rMenuTree.Status) 顶级菜单=$(@($rMenuTree.Body.data).Count); create id=$TempMenuId ($(if($rMenuC.Body){$rMenuC.Body.message}else{''})); update=HTTP $(if($rMenuU){$rMenuU.Status}else{'-'})")

# 2.4 部门
$rDeptTree = Invoke-Api -Path '/system/depts/tree' -Token $admin
$rDeptAll = Invoke-Api -Path '/system/depts/all' -Token $admin
$rDeptU = if ($D_child) { Invoke-Api -Method PUT -Path ("/system/depts/{0}" -f $D_child) -Token $admin -Body @{ parentId = 2; code = "LT_CHILD_$RunTag"; name = '联调测试-下级部门改'; leader = '测试'; phone = '024-00000000'; sortOrder = 99; status = '0'; shareable = 1; remark = '联调测试' } } else { $null }
Expect '2.4' '部门（树/全部/新增/修改）' ($rDeptTree.Status -eq 200 -and $rDeptAll.Status -eq 200 -and $D_child -and $rDeptU.Status -eq 200) ("tree=HTTP $($rDeptTree.Status); all n=$(@($rDeptAll.Body.data).Count); 新增下级部门 id=$D_child; update=HTTP $(if($rDeptU){$rDeptU.Status}else{'-'})")

# 2.5 字典 + 缓存
$dictCode = "LT_DICT_$RunTag"
$rDictC = Invoke-Api -Method POST -Path '/system/dict/types' -Token $admin -Body @{ code = $dictCode; name = '联调测试-字典'; sortOrder = 99; status = '0'; remark = '联调测试' }
$TempDictTypeId = if ($rDictC.Status -eq 200) { [long]$rDictC.Body.data } else { $null }
Track 'DictTypes' $TempDictTypeId
$rItemC = if ($TempDictTypeId) { Invoke-Api -Method POST -Path '/system/dict/items' -Token $admin -Body @{ dictTypeId = $TempDictTypeId; code = 'LT_A'; name = '联调测试-项A'; value = 'A'; sortOrder = 1; status = '0'; remark = '联调测试' } } else { $null }
$TempDictItemId = if ($rItemC -and $rItemC.Status -eq 200) { [long]$rItemC.Body.data } else { $null }
Track 'DictItems' $TempDictItemId
$rItemU = if ($TempDictItemId) { Invoke-Api -Method PUT -Path ("/system/dict/items/{0}" -f $TempDictItemId) -Token $admin -Body @{ dictTypeId = $TempDictTypeId; code = 'LT_A'; name = '联调测试-项A改'; value = 'A'; sortOrder = 1; status = '0'; remark = '联调测试' } } else { $null }
$rData1 = Invoke-Api -Path ("/system/dict/data/{0}" -f $dictCode) -Token $admin
$rData2 = Invoke-Api -Path ("/system/dict/data/{0}" -f $dictCode) -Token $admin
$rDataSeed = Invoke-Api -Path '/system/dict/data/ALARM_TYPE' -Token $admin
$cacheKeys = @(Redis-Lines @('KEYS', 'cache:dict:*'))
$hitKey = @($cacheKeys | Where-Object { $_ -like "*$dictCode*" })
$seedCacheKey = @($cacheKeys | Where-Object { $_ -like '*ALARM_TYPE*' })
$ttl = if ($seedCacheKey.Count -gt 0) { @(Redis-Lines @('TTL', $seedCacheKey[0])) } else { @() }
Expect '2.5' '字典类型/字典项 CRUD' ($TempDictTypeId -and $TempDictItemId -and $rItemU.Status -eq 200 -and $rData1.Status -eq 200 -and @($rData1.Body.data).Count -eq 1) ("typeId=$TempDictTypeId itemId=$TempDictItemId update=HTTP $(if($rItemU){$rItemU.Status}else{'-'}); /dict/data 返回 $(@($rData1.Body.data).Count) 项")
Expect '2.6' '字典缓存命中（Redis cache:dict:*）' ($rData1.Status -eq 200 -and $rData2.Status -eq 200 -and $hitKey.Count -gt 0 -and $seedCacheKey.Count -gt 0) ("Redis 缓存键: $($cacheKeys -join ', '); ALARM_TYPE 缓存 TTL=$($ttl -join ',')s; 连续两次请求均 HTTP $($rData2.Status)")

# 2.7 操作日志与登录日志（异步落库稍等）
Start-Sleep -Milliseconds 1200
$rOper = Invoke-Api -Path '/system/operlogs?pageNum=1&pageSize=5' -Token $admin
$rLoginLog = Invoke-Api -Path '/system/loginlogs?pageNum=1&pageSize=5' -Token $admin
$operCnt = DbScalar "SELECT COUNT(*) FROM sys_oper_log"
$loginCnt = DbScalar "SELECT COUNT(*) FROM sys_login_log"
Expect '2.7a' '登录日志落库并可查询' ($rLoginLog.Status -eq 200 -and [int]$loginCnt -gt 0 -and $rLoginLog.Body.data.total -gt 0) ("GET /system/loginlogs HTTP $($rLoginLog.Status) total=$($rLoginLog.Body.data.total); DB sys_login_log=$loginCnt")
Expect '2.7b' '操作日志落库并可查询' ($rOper.Status -eq 200 -and [int]$operCnt -gt 0 -and $rOper.Body.data.total -gt 0) ("GET /system/operlogs HTTP $($rOper.Status) total=$($rOper.Body.data.total); DB sys_oper_log=$operCnt (已执行 20+ 次带 @Log 的写操作)")

# 部分账号快捷令牌
$cd = $script:T['cd_director']; $o1 = $script:T['officer01']; $o2 = $script:T['officer02']; $cx = $script:T['cx_director']; $an = $script:T['analyst01']; $au = $script:T['auditor01']

# ======================================================================
# 4. 场所
# ======================================================================
Write-Host '=== 4. 场所 ===' -ForegroundColor Cyan
$rP1 = Invoke-Api -Method POST -Path '/places' -Token $cd -Body @{ name = '联调测试-场所A'; placeType = 'COMMUNITY'; address = '联调测试-场所A地址'; longitude = 116.4; latitude = 39.9; manager = '测试负责人'; phone = '024-11110001'; riskLevel = 'HIGH'; isKey = 1; remark = '联调测试' }
$P1 = if ($rP1.Status -eq 200) { [long]$rP1.Body.data } else { $null }
Track 'Places' $P1
$rP1d = if ($P1) { Invoke-Api -Path ("/places/{0}" -f $P1) -Token $cd } else { $null }
$P1code = if ($rP1d -and $rP1d.Status -eq 200) { $rP1d.Body.data.code } else { '' }
$rPw = Invoke-Api -Method POST -Path '/places' -Token $cd -Body @{ name = '联调测试-预警场所'; placeType = 'RENTAL'; address = '联调测试-预警场所地址'; riskLevel = 'HIGH'; isKey = 1; remark = '联调测试-预警规则场景' }
$Pw = if ($rPw.Status -eq 200) { [long]$rPw.Body.data } else { $null }
Track 'Places' $Pw
$rPcx = Invoke-Api -Method POST -Path '/places' -Token $cx -Body @{ name = '联调测试-城西场所'; placeType = 'NETBAR'; address = '联调测试-城西场所地址'; riskLevel = 'LOW'; isKey = 0; remark = '联调测试' }
$Pcx = if ($rPcx.Status -eq 200) { [long]$rPcx.Body.data } else { $null }
Track 'Places' $Pcx
Expect '4.1' '场所新增（号段发号 CS+日期）' ($P1 -and $rPw.Status -eq 200 -and $rPcx.Status -eq 200 -and $P1code -match '^CS\d{8}\d+$') ("P1 id=$P1 code=$P1code; Pw id=$Pw; Pcx id=$Pcx(城西)")

$rP1u = Invoke-Api -Method PUT -Path ("/places/{0}" -f $P1) -Token $cd -Body @{ name = '联调测试-场所A'; placeType = 'COMMUNITY'; address = '联调测试-场所A地址-改'; longitude = 116.41; latitude = 39.91; manager = '测试负责人改'; phone = '024-11110001'; riskLevel = 'HIGH'; isKey = 1; remark = '联调测试-改' }
$rP1d2 = if ($P1) { Invoke-Api -Path ("/places/{0}" -f $P1) -Token $cd } else { $null }
Expect '4.2' '场所修改' ($rP1u.Status -eq 200 -and $rP1d2.Status -eq 200 -and $rP1d2.Body.data.address -eq '联调测试-场所A地址-改' -and $rP1d2.Body.data.manager -eq '测试负责人改') ("PUT HTTP $($rP1u.Status); 详情 address/manager 已更新, alarmCount=$($rP1d2.Body.data.alarmCount)")

# 导入
$hdr = @('场所名称', '场所类别', '详细地址', '经度', '纬度', '负责人', '联系电话', '风险等级', '是否重点关注', '备注')
$fOk = Join-Path $WorkDir 'place-import-ok.xlsx'
New-Xlsx -Path $fOk -Rows @($hdr, @('联调测试-导入场所1', 'COMMUNITY', '联调测试-导入地址1', '116.4', '39.9', '导入负责人1', '024-22220001', 'LOW', '否', '导入测试'), @('联调测试-导入场所2', 'MALL', '联调测试-导入地址2', '', '', '', '', '中', '是', ''))
$rImpOk = Upload-File -Path '/places/import' -Token $cd -FilePath $fOk
$impOkData = if ($rImpOk.Status -eq 200) { $rImpOk.Body.data } else { $null }
$impOkTotal = if ($impOkData) { $impOkData.total } else { -1 }
$impOkSucc = if ($impOkData) { $impOkData.successCount } else { -1 }
Expect '4.3' '场所 Excel 导入成功（模板列：场所名称/场所类别/详细地址）' ($rImpOk.Status -eq 200 -and $impOkTotal -eq 2 -and $impOkSucc -eq 2) ("HTTP $($rImpOk.Status) total=$impOkTotal success=$impOkSucc fail=$(if($impOkData){$impOkData.failCount}else{'-'}) $(if($rImpOk.Status -ne 200){Short $rImpOk}else{''})")

$fDup = Join-Path $WorkDir 'place-import-dup.xlsx'
New-Xlsx -Path $fDup -Rows @($hdr, @('联调测试-导入场所1', 'COMMUNITY', '联调测试-重复地址A', '', '', '', '', 'LOW', '', ''), @('联调测试-文件内重复', 'COMMUNITY', '联调测试-重复地址B', '', '', '', '', 'LOW', '', ''), @('联调测试-文件内重复', 'COMMUNITY', '联调测试-重复地址C', '', '', '', '', 'LOW', '', ''))
$rImpDup = Upload-File -Path '/places/import' -Token $cd -FilePath $fDup
$impDupData = if ($rImpDup.Status -eq 200) { $rImpDup.Body.data } else { $null }
$errTexts = if ($impDupData -and $impDupData.errors) { (@($impDupData.errors) | ForEach-Object { $_.message }) -join ' | ' } else { '' }
$dupShapeOk = ($rImpDup.Status -eq 200 -and $impDupData -and $impDupData.total -eq 3 -and $impDupData.successCount -eq 1 -and $impDupData.failCount -eq 2 -and $errTexts -match '已存在' -and $errTexts -match '重复')
Expect '4.4' '场所导入重复名称报错（已存在 + 文件内重复）' $dupShapeOk ("HTTP $($rImpDup.Status); total=$(if($impDupData){$impDupData.total}else{'-'}) success=$(if($impDupData){$impDupData.successCount}else{'-'}) fail=$(if($impDupData){$impDupData.failCount}else{'-'}); errors=$errTexts $(if($rImpDup.Status -ne 200){Short $rImpDup}else{''})")

$fBad = Join-Path $WorkDir 'place-import-bad.xlsx'
New-Xlsx -Path $fBad -Rows @(@('场所名称', '详细地址'), @('联调测试-缺列场所', '联调测试-缺列地址'))
$rImpBad = Upload-File -Path '/places/import' -Token $cd -FilePath $fBad
Expect '4.5' '场所导入模板缺列被拒（400）' ($rImpBad.Status -eq 400) (Short $rImpBad)

# 记录导入成功的场所 id 以便清理
$impIds = @()
foreach ($nm in @('联调测试-导入场所1', '联调测试-导入场所2', '联调测试-文件内重复')) {
    $fr = Invoke-Api -Path ("/places?pageNum=1&pageSize=10&name={0}" -f (Enc $nm)) -Token $cd
    foreach ($id in (ItemIds $fr.Body.data)) { Track 'Places' $id; $impIds += $id }
}
Write-Host ("导入场所 id: {0}" -f ($impIds -join ','))

# ======================================================================
# 3. 警情
# ======================================================================
Write-Host '=== 3. 警情 ===' -ForegroundColor Cyan
$rALink = Invoke-Api -Method POST -Path '/alarms' -Token $cd -Body @{ title = $Titles.alarmLink; alarmType = 'SECURITY'; alarmTime = $nowStr; placeId = $P1; address = '联调测试-地址A'; longitude = 116.4; latitude = 39.9; reporter = '联调测试报警人'; reporterPhone = $alarmPhone; source = 'PHONE_110'; level = 'IMPORTANT'; description = '联调测试-关联场所'; remark = '联调测试' }
$A_link = if ($rALink.Status -eq 200) { [long]$rALink.Body.data } else { $null }
Track 'Alarms' $A_link
$rALinkD = if ($A_link) { Invoke-Api -Path ("/alarms/{0}" -f $A_link) -Token $cd } else { $null }
$alinkCode = if ($rALinkD -and $rALinkD.Status -eq 200) { $rALinkD.Body.data.code } else { '' }
$rP1c = if ($P1) { Invoke-Api -Path ("/places/{0}" -f $P1) -Token $cd } else { $null }
$p1AfterAdd = if ($rP1c -and $rP1c.Status -eq 200) { $rP1c.Body.data.alarmCount } else { -1 }
$dbAlarm = if ($A_link) { DbScalar ("SELECT CONCAT_WS('|', status, IFNULL(handle_user_id,'NULL'), dept_id, IF(reporter_phone='$alarmPhone','PLAIN','CIPHER'), LENGTH(reporter_phone_hash), IFNULL(code,'')) FROM biz_alarm WHERE id=$A_link") } else { '|||||' }
$dbParts = $dbAlarm -split '\|'
Expect '3.1' '新增警情不传编号，号段发号（JQ+日期+6 位）+ 关联场所 alarm_count +1' ($A_link -and $alinkCode -match '^JQ\d{8}\d{6}$' -and $rALinkD.Body.data.status -eq 'PENDING' -and $p1AfterAdd -eq 1 -and $dbParts[0] -eq 'PENDING' -and $dbParts[3] -eq 'CIPHER' -and $dbParts[4] -eq '64' -and $dbParts[1] -eq 'NULL') ("id=$A_link code=$alinkCode; 详情 status=$($rALinkD.Body.data.status) handleUserId=$($rALinkD.Body.data.handleUserId); P1.alarmCount 0->$p1AfterAdd; DB status=$($dbParts[0]) handle_user_id=$($dbParts[1]) reporter_phone 密文(非明文) hash长度=$($dbParts[4])")

$rAlist = Invoke-Api -Path ("/alarms?pageNum=1&pageSize=10&code={0}" -f (Enc $alinkCode)) -Token $cd
$rOpts = Invoke-Api -Path '/alarms/options' -Token $cd
Expect '3.2' '警情按编号查询 + 下拉选项' ($rAlist.Status -eq 200 -and (Has-Id $rAlist.Body.data $A_link) -and $rOpts.Status -eq 200 -and @($rOpts.Body.data).Count -gt 0) ("GET /alarms?code=$alinkCode total=$($rAlist.Body.data.total) 含新记录=$(Has-Id $rAlist.Body.data $A_link); options n=$(@($rOpts.Body.data).Count)")

$rAnAlarmD = Invoke-Api -Path ("/alarms/{0}" -f $A_link) -Token $an
$cdPhone = $rALinkD.Body.data.reporterPhone
$anPhone = if ($rAnAlarmD.Status -eq 200) { $rAnAlarmD.Body.data.reporterPhone } else { '' }
Expect '3.3' '警情详情报警人电话：有 person:sensitive 明文 / 无权限掩码' ($cdPhone -eq $alarmPhone -and $anPhone -eq $alarmPhoneMask) ("cd_director $(Short $rALinkD) 电话明文匹配=$cdPhone; analyst01 $(Short $rAnAlarmD) 看到 $anPhone (期望 $alarmPhoneMask)")

$rDelLink = Invoke-Api -Method DELETE -Path ("/alarms/{0}" -f $A_link) -Token $cd
$rP1c2 = if ($P1) { Invoke-Api -Path ("/places/{0}" -f $P1) -Token $cd } else { $null }
$p1AfterDel = if ($rP1c2 -and $rP1c2.Status -eq 200) { $rP1c2.Body.data.alarmCount } else { -1 }
Expect '3.4' '删除警情成功且关联场所 alarm_count -1' ($rDelLink.Status -eq 200 -and $p1AfterDel -eq 0) ("DELETE HTTP $($rDelLink.Status); P1.alarmCount $p1AfterAdd -> $p1AfterDel")

# 3.5 处置流转
$rAF = Invoke-Api -Method POST -Path '/alarms' -Token $cd -Body @{ title = $Titles.alarmFlow; alarmType = 'DISPUTE'; alarmTime = $nowStr; address = '联调测试-流转地址'; reporterPhone = '024-00000000'; source = 'WALK_IN'; level = 'NORMAL'; description = '联调测试'; remark = '联调测试' }
$A_flow = if ($rAF.Status -eq 200) { [long]$rAF.Body.data } else { $null }
Track 'Alarms' $A_flow
$rH1 = if ($A_flow) { Invoke-Api -Method POST -Path ("/alarms/{0}/handle" -f $A_flow) -Token $cd -Body @{ handleResult = '已到场处置'; close = $false } } else { $null }
$rH1d = if ($A_flow) { Invoke-Api -Path ("/alarms/{0}" -f $A_flow) -Token $cd } else { $null }
$stProcessing = if ($rH1d -and $rH1d.Status -eq 200) { $rH1d.Body.data.status } else { '' }
$hid = if ($rH1d -and $rH1d.Status -eq 200) { $rH1d.Body.data.handleUserId } else { $null }
$rH2 = if ($A_flow) { Invoke-Api -Method POST -Path ("/alarms/{0}/handle" -f $A_flow) -Token $cd -Body @{ handleResult = '处置完毕结案'; close = $true } } else { $null }
$rH2d = if ($A_flow) { Invoke-Api -Path ("/alarms/{0}" -f $A_flow) -Token $cd } else { $null }
$stClosed = if ($rH2d -and $rH2d.Status -eq 200) { $rH2d.Body.data.status } else { '' }
$closeTimeSet = if ($rH2d -and $rH2d.Status -eq 200) { $null -ne $rH2d.Body.data.closeTime } else { $false }
$rH3 = if ($A_flow) { Invoke-Api -Method POST -Path ("/alarms/{0}/handle" -f $A_flow) -Token $cd -Body @{ handleResult = '非法回退'; close = $false } } else { $null }
$ok35 = ($rH1.Status -eq 200 -and $stProcessing -eq 'PROCESSING' -and $hid -eq 2 -and $rH2.Status -eq 200 -and $stClosed -eq 'CLOSED' -and $closeTimeSet -and $rH3.Status -eq 400 -and $rH3.Body.code -eq 1003)
Expect '3.5' '警情状态机 PENDING→PROCESSING→CLOSED，CLOSED 后再流转被拒' $ok35 ("handle(close=false)=$(Short $rH1) -> $stProcessing(handleUserId=$hid); handle(close=true)=$(Short $rH2) -> $stClosed(closeTime已写=$closeTimeSet); 已结案再流转: $(Short $rH3)")

# 3.6 PENDING -> CLOSED 直接结案
$rAD = Invoke-Api -Method POST -Path '/alarms' -Token $cd -Body @{ title = $Titles.alarmDirect; alarmType = 'TRAFFIC'; alarmTime = $nowStr; address = '联调测试-直接结案地址'; reporterPhone = '024-00000001'; source = 'PATROL'; level = 'NORMAL'; description = '联调测试'; remark = '联调测试' }
$A_direct = if ($rAD.Status -eq 200) { [long]$rAD.Body.data } else { $null }
Track 'Alarms' $A_direct
$rADh = if ($A_direct) { Invoke-Api -Method POST -Path ("/alarms/{0}/handle" -f $A_direct) -Token $cd -Body @{ handleResult = '直接结案'; close = $true } } else { $null }
$rADd = if ($A_direct) { Invoke-Api -Path ("/alarms/{0}" -f $A_direct) -Token $cd } else { $null }
Expect '3.6' '警情 PENDING→CLOSED 直接结案' ($rADh.Status -eq 200 -and $rADd.Body.data.status -eq 'CLOSED' -and $null -ne $rADd.Body.data.closeTime) ("handle(close=true) $(Short $rADh) -> status=$($rADd.Body.data.status), closeTime=$($rADd.Body.data.closeTime)")

# 3.7 修改警情
$rAexp = Invoke-Api -Method POST -Path '/alarms' -Token $cd -Body @{ title = $Titles.alarmExport; alarmType = 'SECURITY'; alarmTime = $nowStr; address = '联调测试-导出地址'; reporter = '联调测试导出报警人'; reporterPhone = $alarmPhone; source = 'PHONE_110'; level = 'NORMAL'; description = '联调测试'; remark = '联调测试' }
$A_exp = if ($rAexp.Status -eq 200) { [long]$rAexp.Body.data } else { $null }
Track 'Alarms' $A_exp
$rAexpU = if ($A_exp) { Invoke-Api -Method PUT -Path ("/alarms/{0}" -f $A_exp) -Token $cd -Body @{ title = $Titles.alarmExportEdited; alarmType = 'SECURITY'; alarmTime = $nowStr; address = '联调测试-导出地址-改'; reporter = '联调测试导出报警人'; reporterPhone = $alarmPhone; source = 'PHONE_110'; level = 'IMPORTANT'; description = '联调测试-改'; remark = '联调测试' } } else { $null }
$rAexpD = if ($A_exp) { Invoke-Api -Path ("/alarms/{0}" -f $A_exp) -Token $cd } else { $null }
Expect '3.7' '修改警情' ($rAexpU.Status -eq 200 -and $rAexpD.Status -eq 200 -and $rAexpD.Body.data.title -eq $Titles.alarmExportEdited -and $rAexpD.Body.data.level -eq 'IMPORTANT') ("PUT $(Short $rAexpU); 详情 title=$($rAexpD.Body.data.title) level=$($rAexpD.Body.data.level)")

# 3.8 游标分页：7 条，其中 3 条时间相同，验证 (alarm_time DESC, id DESC) 与翻页不重不漏
$tBase = $now.AddMinutes(-2)
$cursorTimes = @($tBase, $tBase, $tBase, $tBase.AddSeconds(-10), $tBase.AddSeconds(-10), $tBase.AddSeconds(-20), $tBase.AddSeconds(-30))
$cursorIds = @()
for ($i = 0; $i -lt 7; $i++) {
    $b = @{ title = ($Titles.alarmCursorPrefix + $i); alarmType = 'SECURITY'; alarmTime = $cursorTimes[$i].ToString('yyyy-MM-dd HH:mm:ss'); address = ("联调测试-游标地址-{0}" -f $i); source = 'PHONE_110'; level = 'NORMAL'; description = '联调测试-游标'; remark = '联调测试' }
    $rr = Invoke-Api -Method POST -Path '/alarms' -Token $cd -Body $b
    if ($rr.Status -eq 200) { $id = [long]$rr.Body.data; $cursorIds += $id; Track 'Alarms' $id } else { Write-Host ("游标警情创建失败: " + (Short $rr)) -ForegroundColor Red }
}
$expectedObjs = @()
for ($i = 0; $i -lt $cursorIds.Count; $i++) { $expectedObjs += [pscustomobject]@{ id = $cursorIds[$i]; time = $cursorTimes[$i].ToString('yyyy-MM-dd HH:mm:ss') } }
$expectedOrder = @($expectedObjs | Sort-Object @{ Expression = 'time'; Descending = $true }, @{ Expression = 'id'; Descending = $true } | ForEach-Object { $_.id })
$fetched = @(); $pages = 0; $dup = $false; $hasNextOk = $true; $queryErr = ''
$size = 3; $lastTime = $null; $lastId = $null
while ($true) {
    $q = ("/alarms/cursor?size={0}&title={1}" -f $size, (Enc '联调测试-游标'))
    if ($lastTime) { $q += ("&lastTime={0}&lastId={1}" -f (Enc $lastTime), $lastId) }
    $rc = Invoke-Api -Path $q -Token $cd
    if ($rc.Status -ne 200) { $queryErr = Short $rc; break }
    $pages++
    $data = $rc.Body.data
    foreach ($rec in @($data.records)) {
        if ($fetched -contains [long]$rec.id) { $dup = $true }
        $fetched += [long]$rec.id
    }
    if ($data.hasNext) {
        if (-not $data.nextLastTime -or -not $data.nextLastId) { $hasNextOk = $false; break }
        $lastTime = $data.nextLastTime; $lastId = $data.nextLastId
    } else { break }
    if ($pages -gt 10) { break }
}
$orderOk = (($fetched -join ',') -eq ($expectedOrder -join ','))
$rPage = Invoke-Api -Path ("/alarms?pageNum=1&pageSize=50&title={0}" -f (Enc '联调测试-游标')) -Token $cd
$pageTotal = if ($rPage.Status -eq 200) { $rPage.Body.data.total } else { -1 }
$ok38 = ($queryErr -eq '' -and -not $dup -and $fetched.Count -eq 7 -and $orderOk -and $pages -eq 3 -and $hasNextOk -and $pageTotal -eq 7)
Expect '3.8' '游标分页 /alarms/cursor 连续翻页不重不漏、按 alarm_time DESC,id DESC' $ok38 ("创建 7 条(含 3 条同时间), 翻页 $pages 次共取 $($fetched.Count) 条, 重复=$dup, 排序与期望一致=$orderOk, hasNext 正常=$hasNextOk; 普通分页 total=$pageTotal; 期望顺序=$($expectedOrder -join ',') 实际顺序=$($fetched -join ','); $(if($queryErr){'错误:'+$queryErr})")
$rCurBad = Invoke-Api -Path ("/alarms/cursor?size=5&lastTime={0}" -f (Enc $nowStr)) -Token $cd
Expect '3.8b' '游标参数 lastTime 与 lastId 未成对时 400' ($rCurBad.Status -eq 400) (Short $rCurBad)

# 3.9 导出 xlsx 且电话脱敏
$outExp = Join-Path $WorkDir 'alarms-export.xlsx'
$rExport = Invoke-Api -Path ("/alarms/export?title={0}" -f (Enc $Titles.alarmExportEdited)) -Token $cd -OutFile $outExp
$expSize = if (Test-Path $outExp) { (Get-Item $outExp).Length } else { 0 }
$expSs = if ($expSize -gt 0) { Get-XlsxSharedStrings $outExp } else { '' }
$expHasMask = $expSs.Contains($alarmPhoneMask)
$expHasPlain = $expSs.Contains($alarmPhone)
$expHasTitle = $expSs.Contains($Titles.alarmExportEdited)
$ok39 = ($rExport.Status -eq 200 -and $rExport.ContentType -match 'spreadsheetml' -and $expSize -gt 0 -and $expHasTitle -and $expHasMask -and -not $expHasPlain)
Expect '3.9' '警情导出 /alarms/export 返回 xlsx 且报警人电话脱敏' $ok39 ("HTTP $($rExport.Status), Content-Type=$($rExport.ContentType), 大小=$expSize 字节; xlsx 含标题=$expHasTitle, 含掩码 $alarmPhoneMask=$expHasMask, 含明文=$expHasPlain")

# 3.10 officer01 自建警情可见性（数据权限口径）
$rOffC = Invoke-Api -Method POST -Path '/alarms' -Token $o1 -Body @{ title = $Titles.alarmOfficer; alarmType = 'SECURITY'; alarmTime = $nowStr; address = '联调测试-民警自建地址'; reporter = '联调测试报警人'; reporterPhone = '024-00000002'; source = 'PHONE_110'; level = 'NORMAL'; description = '联调测试-民警自建'; remark = '联调测试' }
$A_off = if ($rOffC.Status -eq 200) { [long]$rOffC.Body.data } else { $null }
Track 'Alarms' $A_off
$rOffD = if ($A_off) { Invoke-Api -Path ("/alarms/{0}" -f $A_off) -Token $o1 } else { $null }
$rOffList = Invoke-Api -Path ("/alarms?pageNum=1&pageSize=10&title={0}" -f (Enc $Titles.alarmOfficer)) -Token $o1
$rOffHandle = if ($A_off) { Invoke-Api -Method POST -Path ("/alarms/{0}/handle" -f $A_off) -Token $o1 -Body @{ handleResult = '民警自行处置'; close = $false } } else { $null }
$rCdOff = if ($A_off) { Invoke-Api -Path ("/alarms/{0}" -f $A_off) -Token $cd } else { $null }
$ok310 = ($rOffC.Status -eq 200 -and $rOffD.Status -eq 200 -and (Has-Id $rOffList.Body.data $A_off) -and $rOffHandle.Status -eq 200)
Expect '3.10' 'officer01（仅本人）新建警情后本人可见/可处置' $ok310 ("officer01 新增 id=$A_off ($(Short $rOffC)); 本人详情=$(Short $rOffD); 本人列表 total=$(if($rOffList.Body){$rOffList.Body.data.total}else{'-'}) 含新记录=$(if($rOffList.Body){(Has-Id $rOffList.Body.data $A_off)}else{'-'}); 本人处警=$(if($rOffHandle){Short $rOffHandle}else{'-'}); 同部门 cd_director 详情=$(Short $rCdOff)")

# 3.11 未承办 & 城西警情 & 共享警情
$rUn = Invoke-Api -Method POST -Path '/alarms' -Token $cd -Body @{ title = $Titles.alarmUnhandled; alarmType = 'SECURITY'; alarmTime = $nowStr; address = '联调测试-未承办地址'; source = 'PHONE_110'; level = 'NORMAL'; description = '联调测试'; remark = '联调测试' }
$A_un = if ($rUn.Status -eq 200) { [long]$rUn.Body.data } else { $null }
Track 'Alarms' $A_un
$rWest = Invoke-Api -Method POST -Path '/alarms' -Token $cx -Body @{ title = $Titles.alarmWest; alarmType = 'DISPUTE'; alarmTime = $nowStr; address = '联调测试-城西地址'; source = 'PHONE_110'; level = 'NORMAL'; description = '联调测试-城西'; remark = '联调测试' }
$A_cx = if ($rWest.Status -eq 200) { [long]$rWest.Body.data } else { $null }
Track 'Alarms' $A_cx
$rShareA = Invoke-Api -Method POST -Path '/alarms' -Token $cd -Body @{ title = $Titles.alarmShare; alarmType = 'CRIMINAL'; alarmTime = $nowStr; address = '联调测试-共享警情地址'; source = 'PHONE_110'; level = 'URGENT'; description = '联调测试-共享'; remark = '联调测试' }
$A_share = if ($rShareA.Status -eq 200) { [long]$rShareA.Body.data } else { $null }
Track 'Alarms' $A_share
Write-Host ("警情补充数据: 未承办=$A_un, 城西=$A_cx, 共享=$A_share")

# ======================================================================
# 5. 人员
# ======================================================================
Write-Host '=== 5. 人员 ===' -ForegroundColor Cyan
$rPsec = Invoke-Api -Method POST -Path '/persons' -Token $cd -Body @{ name = '联调测试-人员甲'; gender = '1'; idNumber = $id1; phone = $ph1; personType = 'CITIZEN'; address = '联调测试-辽宁省沈阳市和平区测试路一号'; riskLevel = 'LOW'; remark = '联调测试' }
$P_sec = if ($rPsec.Status -eq 200) { [long]$rPsec.Body.data } else { $null }
Track 'Persons' $P_sec
$rPsec2 = Invoke-Api -Method POST -Path '/persons' -Token $cd -Body @{ name = '联调测试-人员乙'; gender = '2'; idNumber = $id2; phone = $ph2; personType = 'VICTIM'; address = '联调测试-辽宁省沈阳市铁西区测试路二号'; riskLevel = 'LOW'; remark = '联调测试' }
$P_sec2 = if ($rPsec2.Status -eq 200) { [long]$rPsec2.Body.data } else { $null }
Track 'Persons' $P_sec2
$rPoff = Invoke-Api -Method POST -Path '/persons' -Token $o1 -Body @{ name = '联调测试-人员丙'; gender = '1'; idNumber = $id3; phone = $ph3; personType = 'WITNESS'; address = '联调测试-辽宁省沈阳市皇姑区测试路三号'; riskLevel = 'LOW'; remark = '联调测试-民警创建' }
$P_off = if ($rPoff.Status -eq 200) { [long]$rPoff.Body.data } else { $null }
Track 'Persons' $P_off
$rPsecD = if ($P_sec) { Invoke-Api -Path ("/persons/{0}" -f $P_sec) -Token $cd } else { $null }
$personCode = if ($rPsecD -and $rPsecD.Status -eq 200) { $rPsecD.Body.data.code } else { '' }
$psecMeta = if ($P_sec) { DbScalar ("SELECT CONCAT_WS('|', IFNULL(create_by,''), dept_id) FROM biz_person WHERE id=$P_sec") } else { '|' }
$ok51 = ($P_sec -and $P_sec2 -and $P_off -and $personCode -match '^RY\d{8}\d+$' -and ($psecMeta -split '\|')[1] -eq '2')
Expect '5.1' '人员新增（身份证号/手机号校验通过，编号 RY+日期）' $ok51 ("P_sec id=$P_sec code=$personCode ($(Short $rPsec)); P_sec2=$P_sec2; P_off(民警创建)=$P_off; 默认部门=2")

$dbP = if ($P_sec) { DbScalar ("SELECT CONCAT_WS('|', IF(id_number='$id1','PLAIN','CIPHER'), CHAR_LENGTH(id_number), id_number_hash, IF(phone='$ph1','PLAIN','CIPHER'), CHAR_LENGTH(phone), phone_hash) FROM biz_person WHERE id=$P_sec") } else { '|||||' }
$dbPp = $dbP -split '\|'
$expectIdHash = Get-HmacHex -Plain $id1 -Key $script:HmacKey
$expectPhHash = Get-HmacHex -Plain $ph1 -Key $script:HmacKey
$idCipherOk = ($dbPp[0] -eq 'CIPHER' -and [int]$dbPp[1] -gt 20)
$phCipherOk = ($dbPp[3] -eq 'CIPHER' -and [int]$dbPp[4] -gt 20)
$idHashOk = ($dbPp[2] -eq $expectIdHash)
$phHashOk = ($dbPp[5] -eq $expectPhHash)
Expect '5.2' '人员落库为 AES 密文 + HMAC-SHA256 摘要（无明文）' ($idCipherOk -and $phCipherOk -and $idHashOk -and $phHashOk) ("DB id_number=密文(长度$($dbPp[1]), 明文比对=$($dbPp[0])); id_number_hash 与 HMAC 期望一致=$idHashOk; phone=密文(长度$($dbPp[4]), 明文比对=$($dbPp[3])); phone_hash 一致=$phHashOk")

$rQId = Invoke-Api -Path ("/persons?pageNum=1&pageSize=10&idNumber={0}" -f (Enc $id1)) -Token $cd
$rQPh = Invoke-Api -Path ("/persons?pageNum=1&pageSize=10&phone={0}" -f (Enc $ph1)) -Token $cd
$rQPartial = Invoke-Api -Path ("/persons?pageNum=1&pageSize=10&idNumber={0}" -f (Enc $id1.Substring(0, 10))) -Token $admin
$ok53 = ($rQId.Status -eq 200 -and (Has-Id $rQId.Body.data $P_sec) -and $rQPh.Status -eq 200 -and (Has-Id $rQPh.Body.data $P_sec) -and $rQPartial.Status -eq 200 -and -not (Has-Id $rQPartial.Body.data $P_sec))
Expect '5.3' '人员按身份证号/手机号精确查询（走摘要列）；部分号段不命中' $ok53 ("idNumber 精确查询 total=$($rQId.Body.data.total) 命中=$(Has-Id $rQId.Body.data $P_sec); phone 精确查询 total=$($rQPh.Body.data.total) 命中=$(Has-Id $rQPh.Body.data $P_sec); 身份证前 10 位查询 total=$($rQPartial.Body.data.total)")

$rAdmD = Invoke-Api -Path ("/persons/{0}" -f $P_sec) -Token $admin
$rCdD = Invoke-Api -Path ("/persons/{0}" -f $P_sec) -Token $cd
$rAnD = if ($P_sec) { Invoke-Api -Path ("/persons/{0}" -f $P_sec) -Token $an } else { $null }
$admPlain = ($rAdmD.Status -eq 200 -and $rAdmD.Body.data.idNumber -eq $id1 -and $rAdmD.Body.data.phone -eq $ph1)
$cdPlain = ($rCdD.Status -eq 200 -and $rCdD.Body.data.idNumber -eq $id1 -and $rCdD.Body.data.phone -eq $ph1)
$anMasked = ($rAnD -and $rAnD.Status -eq 200 -and $rAnD.Body.data.idNumber -eq $id1Mask -and $rAnD.Body.data.phone -eq $ph1Mask)
$anId = if ($rAnD -and $rAnD.Body) { $rAnD.Body.data.idNumber } else { '' }
$anPh = if ($rAnD -and $rAnD.Body) { $rAnD.Body.data.phone } else { '' }
Expect '5.4' '人员敏感字段：有 person:sensitive（admin/cd_director）明文，无权限（analyst01）掩码' ($admPlain -and $cdPlain -and $anMasked) ("admin 明文=$admPlain; cd_director 明文=$cdPlain; analyst01 $(Short $rAnD) idNumber=$anId phone=$anPh (期望 $id1Mask / $ph1Mask)")

$rAnList = Invoke-Api -Path ("/persons?pageNum=1&pageSize=10&name={0}" -f (Enc '联调测试-人员甲')) -Token $an
$anListMasked = $false
if ($rAnList.Status -eq 200) { foreach ($rec in @($rAnList.Body.data.records)) { if ([long]$rec.id -eq $P_sec -and $rec.idNumber -eq $id1Mask -and $rec.phone -eq $ph1Mask) { $anListMasked = $true } } }
Expect '5.4b' '人员列表 analyst01 同样掩码' ($rAnList.Status -eq 200 -and $anListMasked) ("$(Short $rAnList); list total=$($rAnList.Body.data.total), 命中记录脱敏=$anListMasked")

$rDupId = Invoke-Api -Method POST -Path '/persons' -Token $cd -Body @{ name = '联调测试-重复证件'; gender = '1'; idNumber = $id1; phone = $ph2; personType = 'CITIZEN'; remark = '联调测试' }
Expect '5.5' '重复身份证号新增被拒（409）' ($rDupId.Status -eq 409) (Short $rDupId)

$rPsecU = Invoke-Api -Method PUT -Path ("/persons/{0}" -f $P_sec) -Token $cd -Body @{ name = '联调测试-人员甲改'; gender = '1'; personType = 'CITIZEN'; address = '联调测试-辽宁省沈阳市和平区测试路一号'; riskLevel = 'LOW'; remark = '联调测试-改' }
$rPsecU2 = Invoke-Api -Path ("/persons/{0}" -f $P_sec) -Token $cd
$dbPhoneStill = if ($P_sec) { DbScalar ("SELECT IF(phone_hash='$expectPhHash', 'OK', 'CHANGED') FROM biz_person WHERE id=$P_sec") } else { '' }
Expect '5.6' '人员修改（未传证件/手机保持原值）' ($rPsecU.Status -eq 200 -and $rPsecU2.Body.data.name -eq '联调测试-人员甲改' -and $dbPhoneStill -eq 'OK') ("PUT HTTP $($rPsecU.Status); 新姓名=$($rPsecU2.Body.data.name); 手机摘要保持原值=$dbPhoneStill")

$outPexp = Join-Path $WorkDir 'persons-export.xlsx'
$rPexp = Invoke-Api -Path ("/persons/export?name={0}" -f (Enc '联调测试-人员')) -Token $cd -OutFile $outPexp
$pSize = if (Test-Path $outPexp) { (Get-Item $outPexp).Length } else { 0 }
$pSs = if ($pSize -gt 0) { Get-XlsxSharedStrings $outPexp } else { '' }
$pHasMask = $pSs.Contains($id1Mask) -and $pSs.Contains($ph1Mask)
$pHasPlain = $pSs.Contains($id1) -or $pSs.Contains($ph1)
Expect '5.7' '人员导出脱敏（身份证/手机掩码，无明文）' ($rPexp.Status -eq 200 -and $pSize -gt 0 -and $pHasMask -and -not $pHasPlain) ("HTTP $($rPexp.Status), 大小=$pSize; xlsx 含掩码=$pHasMask, 含明文=$pHasPlain")

# 人员数据权限
$rO2List = Invoke-Api -Path ("/persons?pageNum=1&pageSize=50&name={0}" -f (Enc '联调测试-人员')) -Token $o2
$rO2D = if ($P_off) { Invoke-Api -Path ("/persons/{0}" -f $P_off) -Token $o2 } else { $null }
$rO2U = if ($P_off) { Invoke-Api -Method PUT -Path ("/persons/{0}" -f $P_off) -Token $o2 -Body @{ name = '越权修改'; personType = 'WITNESS' } } else { $null }
$rO2Del = if ($P_off) { Invoke-Api -Method DELETE -Path ("/persons/{0}" -f $P_off) -Token $o2 } else { $null }
$o2ListEmpty = ($rO2List.Status -eq 200 -and @($rO2List.Body.data.records).Count -eq 0)
Expect '9.4' 'officer02（仅本人）列表看不到同部门他人创建的人员；按 ID 访问/修改/删除 403' ($o2ListEmpty -and $rO2D.Status -eq 403 -and $rO2U.Status -eq 403 -and $rO2Del.Status -eq 403) ("officer02 人员列表 total=$($rO2List.Body.data.total); 详情=$(Short $rO2D); 修改=$(Short $rO2U); 删除=$(Short $rO2Del)")

$rO1List = Invoke-Api -Path ("/persons?pageNum=1&pageSize=50&name={0}" -f (Enc '联调测试-人员')) -Token $o1
$rO1Dsec = Invoke-Api -Path ("/persons/{0}" -f $P_sec) -Token $o1
$ok95 = ($rO1List.Status -eq 200 -and (Has-Id $rO1List.Body.data $P_off) -and -not (Has-Id $rO1List.Body.data $P_sec) -and $rO1Dsec.Status -eq 403)
Expect '9.5' 'officer01（仅本人）只看到自己创建的人员丙，列表口径与详情口径一致' $ok95 ("officer01 人员列表 ids=$((ItemIds $rO1List.Body.data) -join ',') (仅含自己创建的 $P_off); 详情他人人员甲=$(Short $rO1Dsec)")

$rCxDsec = Invoke-Api -Path ("/persons/{0}" -f $P_sec) -Token $cx
Expect '9.6' 'cx_director（城西）跨部门访问城东人员详情 403' ($rCxDsec.Status -eq 403) (Short $rCxDsec)

$rPdelOk = Invoke-Api -Method POST -Path '/persons' -Token $cd -Body @{ name = '联调测试-待删人员'; gender = '1'; idNumber = ('21010219900404' + (($baseNum + 5) % 1000).ToString('000') + '2'); phone = ('135' + (10000000 + (($baseNum * 29 + 6) % 90000000)).ToString()); personType = 'OTHER'; remark = '联调测试-删除' }
$P_del = if ($rPdelOk.Status -eq 200) { [long]$rPdelOk.Body.data } else { $null }
Track 'Persons' $P_del
$rPdel = if ($P_del) { Invoke-Api -Method DELETE -Path ("/persons/{0}" -f $P_del) -Token $cd } else { $null }
$delFlag = if ($P_del) { DbScalar ("SELECT del_flag FROM biz_person WHERE id=$P_del") } else { '' }
Expect '5.8' '人员删除（未被案件关联）成功（逻辑删除 del_flag=1）' ($rPdel.Status -eq 200 -and $delFlag -eq '1') ("DELETE HTTP $(if($rPdel){$rPdel.Status}else{'-'}); DB del_flag=$delFlag")

# ======================================================================
# 6. 物品
# ======================================================================
Write-Host '=== 6. 物品 ===' -ForegroundColor Cyan
$rIoff = Invoke-Api -Method POST -Path '/items' -Token $o1 -Body @{ name = '联调测试-物品民警'; itemType = 'PHONE'; quantity = 1; value = 100.50; keeper = '张磊'; remark = '联调测试' }
$I_off = if ($rIoff.Status -eq 200) { [long]$rIoff.Body.data } else { $null }
Track 'Items' $I_off
$rIoffD = if ($I_off) { Invoke-Api -Path ("/items/{0}" -f $I_off) -Token $o1 } else { $null }
$itemCode = if ($rIoffD -and $rIoffD.Status -eq 200) { $rIoffD.Body.data.code } else { '' }
$itemDept = if ($rIoffD -and $rIoffD.Status -eq 200) { $rIoffD.Body.data.deptId } else { -1 }
$itemStatus = if ($rIoffD -and $rIoffD.Status -eq 200) { $rIoffD.Body.data.status } else { '' }
$dbItem = if ($I_off) { DbScalar ("SELECT CONCAT_WS('|', dept_id, IFNULL(create_by,''), IFNULL(status,'')) FROM biz_item WHERE id=$I_off") } else { '||' }
$dbItemParts = $dbItem -split '\|'
Expect '6.1' '物品新增（不传 deptId 默认当前部门，默认状态 IN_STOCK）' ($I_off -and $itemCode -match '^WP\d{8}\d+$' -and $itemDept -eq 2 -and $itemStatus -eq 'IN_STOCK' -and $dbItemParts[0] -eq '2' -and $dbItemParts[1] -eq 'officer01') ("id=$I_off code=$itemCode deptId=$itemDept status=$itemStatus ($(Short $rIoff)); DB dept_id/create_by=$dbItem")

$rIoffU = Invoke-Api -Method PUT -Path ("/items/{0}" -f $I_off) -Token $o1 -Body @{ name = '联调测试-物品民警-改'; itemType = 'PHONE'; quantity = 2; value = 200.75; status = 'RETURNED'; keeper = '张磊'; remark = '联调测试-改' }
$rIoffD2 = if ($I_off) { Invoke-Api -Path ("/items/{0}" -f $I_off) -Token $o1 } else { $null }
Expect '6.2' '物品修改' ($rIoffU.Status -eq 200 -and $rIoffD2.Body.data.name -eq '联调测试-物品民警-改' -and $rIoffD2.Body.data.quantity -eq 2 -and $rIoffD2.Body.data.status -eq 'RETURNED') ("PUT $(Short $rIoffU); 详情 name=$($rIoffD2.Body.data.name) quantity=$($rIoffD2.Body.data.quantity) status=$($rIoffD2.Body.data.status)")

$rIoff2D = if ($I_off) { Invoke-Api -Path ("/items/{0}" -f $I_off) -Token $o2 } else { $null }
$rIoff2List = Invoke-Api -Path ("/items?pageNum=1&pageSize=20&name={0}" -f (Enc '联调测试-物品民警')) -Token $o2
$rIoffCd = Invoke-Api -Method DELETE -Path ("/items/{0}" -f $I_off) -Token $cd
$dbItemDel = if ($I_off) { DbScalar ("SELECT del_flag FROM biz_item WHERE id=$I_off") } else { '' }
Expect '6.3' '物品删除（cd_director 同部门）+ officer02（仅本人）看不到他人创建的物品（列表/详情 403）' ($rIoff2D.Status -eq 403 -and $rIoff2List.Status -eq 200 -and @($rIoff2List.Body.data.records).Count -eq 0 -and $rIoffCd.Status -eq 200 -and $dbItemDel -eq '1') ("officer02 详情=$(Short $rIoff2D), 列表 total=$($rIoff2List.Body.data.total); DELETE $(Short $rIoffCd), DB del_flag=$dbItemDel")

$rIcase = Invoke-Api -Method POST -Path '/items' -Token $cd -Body @{ name = '联调测试-涉案物品'; itemType = 'COMPUTER'; quantity = 1; value = 5000.00; keeper = '李明'; remark = '联调测试-关联案件' }
$I_case = if ($rIcase.Status -eq 200) { [long]$rIcase.Body.data } else { $null }
Track 'Items' $I_case
Write-Host ("涉案物品 id=$I_case")

# ======================================================================
# 7. 案件
# ======================================================================
Write-Host '=== 7. 案件 ===' -ForegroundColor Cyan
$rC1 = Invoke-Api -Method POST -Path '/cases' -Token $cd -Body @{ name = '联调测试-案件一'; caseType = 'THEFT'; filingTime = $filingStr; alarmId = $A_share; placeId = $P1; officerId = 3; amount = 1000.50; description = '联调测试-案件一'; remark = '联调测试' }
$C1 = if ($rC1.Status -eq 200) { [long]$rC1.Body.data } else { $null }
Track 'Cases' $C1
$rC2 = Invoke-Api -Method POST -Path '/cases' -Token $cd -Body @{ name = '联调测试-案件二'; caseType = 'FRAUD'; filingTime = $filingStr; officerId = 4; amount = 200.00; description = '联调测试-案件二'; remark = '联调测试' }
$C2 = if ($rC2.Status -eq 200) { [long]$rC2.Body.data } else { $null }
Track 'Cases' $C2
$rC3 = Invoke-Api -Method POST -Path '/cases' -Token $cd -Body @{ name = '联调测试-案件三'; caseType = 'OTHER'; filingTime = $filingStr; officerId = 4; amount = 10.00; description = '联调测试-案件三'; remark = '联调测试' }
$C3 = if ($rC3.Status -eq 200) { [long]$rC3.Body.data } else { $null }
Track 'Cases' $C3
$rC1d = if ($C1) { Invoke-Api -Path ("/cases/{0}" -f $C1) -Token $cd } else { $null }
$c1Code = if ($rC1d -and $rC1d.Status -eq 200) { $rC1d.Body.data.code } else { '' }
$c1AlarmCode = if ($rC1d -and $rC1d.Status -eq 200) { $rC1d.Body.data.alarmCode } else { '' }
$ok71 = ($C1 -and $C2 -and $c1Code -match '^AJ\d{8}\d+$' -and $rC1d.Body.data.status -eq 'NOT_FILED' -and $rC1d.Body.data.deptId -eq 2 -and $rC1d.Body.data.alarmId -eq $A_share -and $rC1d.Body.data.officerId -eq 3 -and $c1AlarmCode -match '^JQ')
Expect '7.1' '案件新增（关联警情/场所/承办民警，编号 AJ+日期，默认 NOT_FILED）' $ok71 ("C1 id=$C1 code=$c1Code ($(Short $rC1)) status=$($rC1d.Body.data.status) alarmId=$($rC1d.Body.data.alarmId)(code=$c1AlarmCode) officerId=$($rC1d.Body.data.officerId); C2 id=$C2 ($(Short $rC2))")

$c1UpdateBase = @{ name = '联调测试-案件一'; caseType = 'THEFT'; filingTime = $filingStr; alarmId = $A_share; placeId = $P1; officerId = 3; amount = 1000.50; description = '联调测试-案件一'; remark = '联调测试' }
$rSt1 = Invoke-Api -Method PUT -Path ("/cases/{0}" -f $C1) -Token $cd -Body ($c1UpdateBase + @{ status = 'INVESTIGATING' })
$rSt2 = Invoke-Api -Method PUT -Path ("/cases/{0}" -f $C1) -Token $cd -Body ($c1UpdateBase + @{ status = 'CLOSED' })
$rSt3 = Invoke-Api -Method PUT -Path ("/cases/{0}" -f $C1) -Token $cd -Body ($c1UpdateBase + @{ status = 'BOGUS' })
$rSt4 = Invoke-Api -Method PUT -Path ("/cases/{0}" -f $C1) -Token $cd -Body ($c1UpdateBase + @{ status = 'FILED' })
$rSt5 = Invoke-Api -Method PUT -Path ("/cases/{0}" -f $C1) -Token $cd -Body ($c1UpdateBase + @{ status = 'NOT_FILED' })
$rSt6 = Invoke-Api -Method PUT -Path ("/cases/{0}" -f $C1) -Token $cd -Body ($c1UpdateBase + @{ status = 'INVESTIGATING' })
$rSt7 = Invoke-Api -Method POST -Path ("/cases/{0}/close" -f $C1) -Token $cd
$rSt8 = Invoke-Api -Method PUT -Path ("/cases/{0}" -f $C1) -Token $cd -Body ($c1UpdateBase + @{ status = 'FILED' })
$rSt9 = Invoke-Api -Method POST -Path ("/cases/{0}/close" -f $C1) -Token $cd
$rC1dSt = Invoke-Api -Path ("/cases/{0}" -f $C1) -Token $cd
$ok72 = ($rSt1.Status -eq 400 -and $rSt1.Body.code -eq 1003 -and $rSt2.Status -eq 400 -and $rSt2.Body.code -eq 1003 -and $rSt3.Status -eq 400 -and $rSt4.Status -eq 200 -and $rSt5.Status -eq 400 -and $rSt5.Body.code -eq 1003 -and $rSt6.Status -eq 200 -and $rSt7.Status -eq 200 -and $rSt8.Status -eq 400 -and $rSt8.Body.code -eq 1003 -and $rSt9.Status -eq 400 -and $rC1dSt.Body.data.status -eq 'CLOSED' -and $null -ne $rC1dSt.Body.data.closeTime)
Expect '7.2' '案件状态机 NOT_FILED→FILED→INVESTIGATING→CLOSED，非法流转被拒' $ok72 ("NOT_FILED→INVESTIGATING=$(Short $rSt1); NOT_FILED→CLOSED=$(Short $rSt2); 非法状态=$(Short $rSt3); →FILED HTTP $($rSt4.Status); →NOT_FILED(回退)=$(Short $rSt5); →INVESTIGATING HTTP $($rSt6.Status); POST close HTTP $($rSt7.Status); CLOSED→FILED=$(Short $rSt8); 重复 close=$(Short $rSt9); 最终 status=$($rC1dSt.Body.data.status) closeTime=$($rC1dSt.Body.data.closeTime)")

$c2Base = @{ name = '联调测试-案件二'; caseType = 'FRAUD'; filingTime = $filingStr; officerId = 4; amount = 200.00; description = '联调测试-案件二'; remark = '联调测试' }
$rC2f = Invoke-Api -Method PUT -Path ("/cases/{0}" -f $C2) -Token $cd -Body ($c2Base + @{ status = 'FILED' })
$rC2c = Invoke-Api -Method POST -Path ("/cases/{0}/close" -f $C2) -Token $cd
$rC2d = Invoke-Api -Path ("/cases/{0}" -f $C2) -Token $cd
Expect '7.3' '案件 FILED→CLOSED 允许' ($rC2f.Status -eq 200 -and $rC2c.Status -eq 200 -and $rC2d.Body.data.status -eq 'CLOSED') ("→FILED $(Short $rC2f); POST close $(Short $rC2c); status=$($rC2d.Body.data.status)")

# 7.4 关联人员
$rCp1 = Invoke-Api -Method PUT -Path ("/cases/{0}/persons" -f $C1) -Token $cd -Body @(@{ personId = $P_sec; roleType = 'BAD_ROLE'; remark = '非法角色' })
$rCp2 = Invoke-Api -Method PUT -Path ("/cases/{0}/persons" -f $C1) -Token $cd -Body @(@{ personId = $P_sec; roleType = 'SUSPECT' }, @{ personId = $P_sec; roleType = 'SUSPECT' })
$rCp3 = Invoke-Api -Method PUT -Path ("/cases/{0}/persons" -f $C1) -Token $cd -Body @(@{ personId = 99999999; roleType = 'SUSPECT' })
$rCp4 = Invoke-Api -Method PUT -Path ("/cases/{0}/persons" -f $C1) -Token $cd -Body @(@{ personId = $P_sec; roleType = 'SUSPECT'; remark = '联调测试' }, @{ personId = $P_sec2; roleType = 'VICTIM'; remark = '联调测试' })
$rCp5 = Invoke-Api -Method PUT -Path ("/cases/{0}/persons" -f $C1) -Token $cd -Body @(@{ personId = $P_sec; roleType = 'SUSPECT'; remark = '联调测试-覆盖' }, @{ personId = $P_sec2; roleType = 'VICTIM'; remark = '联调测试' })
$rC1dP = Invoke-Api -Path ("/cases/{0}" -f $C1) -Token $cd
$cpCount = if ($rC1dP.Status -eq 200 -and $rC1dP.Body.data.persons) { @($rC1dP.Body.data.persons).Count } else { -1 }
$cpDb = if ($C1) { DbScalar ("SELECT COUNT(*) FROM biz_case_person WHERE case_id=$C1") } else { '-1' }
$ok74 = ($rCp1.Status -eq 400 -and (Short $rCp1) -match '非法的人员角色' -and $rCp2.Status -eq 400 -and $rCp3.Status -eq 400 -and $rCp4.Status -eq 200 -and $rCp5.Status -eq 200 -and $cpCount -eq 2 -and $cpDb -eq '2')
Expect '7.4' '案件关联人员：角色字典校验/重复校验/人员存在校验/覆盖式保存' $ok74 ("非法角色=$(Short $rCp1); 重复角色=$(Short $rCp2); 不存在人员=$(Short $rCp3); 正常关联 HTTP $($rCp4.Status); 覆盖保存 HTTP $($rCp5.Status); 详情 persons=$cpCount DB=$cpDb 条")

$rDelLinked = Invoke-Api -Method DELETE -Path ("/persons/{0}" -f $P_sec) -Token $admin
Expect '5.9' '删除已被案件关联的人员被拒' ($rDelLinked.Status -eq 400 -and (Short $rDelLinked) -match '关联') (Short $rDelLinked)

# 7.5 物品关联案件 -> 删除案件后 case_id 置空
$itemLinkBody = @{ name = '联调测试-涉案物品'; itemType = 'COMPUTER'; quantity = 1; value = 5000.00; status = 'SEIZED'; keeper = '李明'; caseId = $C2; remark = '联调测试-关联案件' }
$rIL = if ($I_case) { Invoke-Api -Method PUT -Path ("/items/{0}" -f $I_case) -Token $cd -Body $itemLinkBody } else { $null }
$itemCaseBefore = if ($I_case) { DbScalar ("SELECT IFNULL(case_id,'NULL') FROM biz_item WHERE id=$I_case") } else { '' }
$rC2del = Invoke-Api -Method DELETE -Path ("/cases/{0}" -f $C2) -Token $cd
$itemCaseAfter = if ($I_case) { DbScalar ("SELECT IFNULL(case_id,'NULL') FROM biz_item WHERE id=$I_case") } else { '' }
$c2AfterDel = if ($C2) { DbScalar ("SELECT del_flag FROM biz_case WHERE id=$C2") } else { '' }
$rC2d404 = Invoke-Api -Path ("/cases/{0}" -f $C2) -Token $cd
$ok75 = ($rIL -and $rIL.Status -eq 200 -and $itemCaseBefore -eq "$C2" -and $rC2del.Status -eq 200 -and $itemCaseAfter -eq 'NULL' -and $c2AfterDel -eq '1')
Expect '7.5' '删除案件：案件逻辑删除、关联物品 case_id 置空' $ok75 ("物品关联后 case_id=$itemCaseBefore; DELETE /cases/$C2 HTTP $($rC2del.Status); 删除后物品 case_id=$itemCaseAfter, 案件 del_flag=$c2AfterDel")
Expect '7.5b' '已删除案件按 ID 查询返回 404' ($rC2d404.Status -eq 404) (Short $rC2d404)

$outCexp = Join-Path $WorkDir 'cases-export.xlsx'
$rCexp = Invoke-Api -Path ("/cases/export?name={0}" -f (Enc '联调测试-案件')) -Token $cd -OutFile $outCexp
$cSize = if (Test-Path $outCexp) { (Get-Item $outCexp).Length } else { 0 }
$cSs = if ($cSize -gt 0) { Get-XlsxSharedStrings $outCexp } else { '' }
Expect '7.6' '案件导出 /cases/export 返回 xlsx' ($rCexp.Status -eq 200 -and $cSize -gt 0 -and $cSs.Contains('联调测试-案件一')) ("HTTP $($rCexp.Status), 大小=$cSize, 含案件一=$($cSs.Contains('联调测试-案件一'))")

# 7.7 案件数据权限
$rO1Cd = Invoke-Api -Path ("/cases/{0}" -f $C1) -Token $o1
$rO2Cd = Invoke-Api -Path ("/cases/{0}" -f $C1) -Token $o2
$rO2Cu = Invoke-Api -Method PUT -Path ("/cases/{0}" -f $C1) -Token $o2 -Body $c1UpdateBase
$rO2Cc = Invoke-Api -Method POST -Path ("/cases/{0}/close" -f $C1) -Token $o2
$rCxCd = Invoke-Api -Path ("/cases/{0}" -f $C1) -Token $cx
$rCxCu = Invoke-Api -Method PUT -Path ("/cases/{0}" -f $C1) -Token $cx -Body $c1UpdateBase
$rO2ListC = Invoke-Api -Path ("/cases?pageNum=1&pageSize=20&name={0}" -f (Enc '联调测试-案件')) -Token $o2
$ok97 = ($rO1Cd.Status -eq 200 -and $rO2Cd.Status -eq 403 -and $rO2Cu.Status -eq 403 -and $rO2Cc.Status -eq 403 -and $rCxCd.Status -eq 403 -and $rCxCu.Status -eq 403 -and $rO2ListC.Status -eq 200 -and -not (Has-Id $rO2ListC.Body.data $C1))
Expect '9.7' '案件数据权限：officer01（承办）可看；officer02（同部门非承办）/cx_director（跨部门）查看/修改/结案 403' $ok97 ("officer01(承办)详情 HTTP $($rO1Cd.Status); officer02 详情=$(Short $rO2Cd) 修改=$(Short $rO2Cu) 结案=$(Short $rO2Cc) 列表含C1=$(Has-Id $rO2ListC.Body.data $C1); cx_director 详情=$(Short $rCxCd) 修改=$(Short $rCxCu)")

# ======================================================================
# 8. 数据共享
# ======================================================================
Write-Host '=== 8. 数据共享 ===' -ForegroundColor Cyan
$rS1 = Invoke-Api -Method POST -Path '/shares' -Token $cd -Body @{ toDeptId = 3; dataType = 'ALARM'; dataIds = @($A_share); reason = '联调测试-共享警情'; expireHours = 2 }
$S1 = if ($rS1.Status -eq 200) { [long]$rS1.Body.data } else { $null }
Track 'Shares' $S1
$dbS = if ($S1) { DbScalar ("SELECT CONCAT_WS('|', code, from_dept_id, to_dept_id, status, data_type, data_count, TIMESTAMPDIFF(SECOND, apply_time, expire_time), IFNULL(apply_user_id,'')) FROM biz_share_record WHERE id=$S1") } else { '|||||||' }
$sParts = $dbS -split '\|'
$ok81 = ($S1 -and $sParts[3] -eq 'PENDING' -and $sParts[1] -eq '2' -and $sParts[2] -eq '3' -and $sParts[4] -eq 'ALARM' -and [int]$sParts[6] -eq 7200 -and $sParts[0] -match '^GX')
Expect '8.1' '发起共享申请：PENDING、双方部门、授权有效期 expire_time=apply_time+2h 正确写入' $ok81 ("S1 id=$S1 ($(Short $rS1)) code=$($sParts[0]) status=$($sParts[3]) from=$($sParts[1]) to=$($sParts[2]) type=$($sParts[4]) count=$($sParts[5]) expire-apply=$($sParts[6])s (期望 7200)")

$rSsame = Invoke-Api -Method POST -Path '/shares' -Token $cd -Body @{ toDeptId = 2; dataType = 'ALARM'; dataIds = @($A_share); reason = '联调测试-本部门'; expireHours = 1 }
$rScross = Invoke-Api -Method POST -Path '/shares' -Token $cd -Body @{ toDeptId = 3; dataType = 'ALARM'; dataIds = @($A_cx); reason = '联调测试-越权共享'; expireHours = 1 }
Expect '8.2' '共享前置校验：不能共享给本部门、不能共享数据范围外的数据' ($rSsame.Status -eq 400 -and $rScross.Status -eq 403) ("同部门共享=$(Short $rSsame); 共享城西警情(超范围)=$(Short $rScross)")

$rSself = Invoke-Api -Method PUT -Path ("/shares/{0}/approve" -f $S1) -Token $cd -Body @{ approved = $true; note = '自批' }
$rSother = Invoke-Api -Method PUT -Path ("/shares/{0}/approve" -f $S1) -Token $au -Body @{ approved = $true; note = '非接收部门审批' }
Expect '8.3' '审批越权：申请人本人/非接收部门人员审批被拒（403）' ($rSself.Status -eq 403 -and $rSother.Status -eq 403) ("申请人 cd_director 自批=$(Short $rSself); 同属发起部门 auditor01 审批=$(Short $rSother)")

$rSapp = Invoke-Api -Method PUT -Path ("/shares/{0}/approve" -f $S1) -Token $cx -Body @{ approved = $true; note = '联调测试-同意' }
$rSappD = Invoke-Api -Path ("/shares/{0}" -f $S1) -Token $cx
$ok84 = ($rSapp.Status -eq 200 -and $rSappD.Status -eq 200 -and $rSappD.Body.data.status -eq 'APPROVED' -and $rSappD.Body.data.approveUserId -eq 7 -and $null -ne $rSappD.Body.data.approveTime)
Expect '8.4' '接收部门 cx_director 审批通过 → APPROVED' $ok84 ("approve $(Short $rSapp); 详情 status=$($rSappD.Body.data.status) approveUserId=$($rSappD.Body.data.approveUserId) approveTime=$($rSappD.Body.data.approveTime)")

$rSrecv = Invoke-Api -Method PUT -Path ("/shares/{0}/receive" -f $S1) -Token $cx
$rSrecvD = Invoke-Api -Path ("/shares/{0}" -f $S1) -Token $cx
$rSrecv2 = Invoke-Api -Method PUT -Path ("/shares/{0}/receive" -f $S1) -Token $cx
$ok85 = ($rSrecv.Status -eq 200 -and $rSrecvD.Body.data.status -eq 'RECEIVED' -and $rSrecv2.Status -eq 400 -and $rSrecv2.Body.code -eq 1003)
Expect '8.5' '接收方确认接收 → RECEIVED；重复接收被拒' $ok85 ("receive $(Short $rSrecv); 详情 status=$($rSrecvD.Body.data.status); 再次 receive=$(Short $rSrecv2)")

$rSdata = Invoke-Api -Path ("/shares/{0}/data" -f $S1) -Token $cx
$sdataIds = @()
if ($rSdata.Status -eq 200 -and $rSdata.Body.data) { $sdataIds = @($rSdata.Body.data | ForEach-Object { [long]$_.id }) }
$sdataTitle = if ($rSdata.Status -eq 200 -and @($rSdata.Body.data).Count -gt 0) { $rSdata.Body.data[0].title } else { '' }
Expect '8.6' '接收方查看共享数据快照（含被共享警情）' ($rSdata.Status -eq 200 -and ($sdataIds -contains $A_share) -and $sdataTitle -eq $Titles.alarmShare) ("GET /shares/$S1/data HTTP $($rSdata.Status), 返回 $($sdataIds.Count) 条, ids=$($sdataIds -join ','), title=$sdataTitle")

# 8.7 第三方越权（临时账号：dept 4 + 角色 5，具备 share:apply:query）
Write-Host '临时账号登录用于越权/登出/锁定测试...' -ForegroundColor DarkGray
$tempLogin = Get-Token $tempUser $tempPassReset
$script:T['temp'] = $tempLogin.accessToken
$rThirdD = Invoke-Api -Path ("/shares/{0}" -f $S1) -Token $script:T['temp']
$rThirdData = Invoke-Api -Path ("/shares/{0}/data" -f $S1) -Token $script:T['temp']
$rThirdListA = Invoke-Api -Path '/shares?direction=APPLY&pageNum=1&pageSize=20' -Token $script:T['temp']
$rThirdListD = Invoke-Api -Path '/shares?direction=APPROVE&pageNum=1&pageSize=20' -Token $script:T['temp']
$ok87 = ($rThirdD.Status -eq 403 -and $rThirdData.Status -eq 403 -and $rThirdListA.Status -eq 200 -and -not (Has-Id $rThirdListA.Body.data $S1) -and $rThirdListD.Status -eq 200 -and -not (Has-Id $rThirdListD.Body.data $S1))
Expect '8.7' '第三方部门（dept 4）访问共享详情/快照 403，列表不含该记录' $ok87 ("第三方详情=$(Short $rThirdD); 快照=$(Short $rThirdData); APPLY 列表 total=$($rThirdListA.Body.data.total) 含S1=$(Has-Id $rThirdListA.Body.data $S1); APPROVE 列表 total=$($rThirdListD.Body.data.total)")

$rCdList = Invoke-Api -Path '/shares?direction=APPLY&pageNum=1&pageSize=20' -Token $cd
$rCxList = Invoke-Api -Path '/shares?direction=APPROVE&pageNum=1&pageSize=20' -Token $cx
$rAuList = Invoke-Api -Path '/shares?direction=APPROVE&pageNum=1&pageSize=20' -Token $au
Expect '8.8' '共享列表方向隔离：发起方 APPLY 可见 / 接收方 APPROVE 可见 / 发起部门在 APPROVE 不可见' ((Has-Id $rCdList.Body.data $S1) -and (Has-Id $rCxList.Body.data $S1) -and -not (Has-Id $rAuList.Body.data $S1)) ("cd_director APPLY 含S1=$(Has-Id $rCdList.Body.data $S1); cx_director APPROVE 含S1=$(Has-Id $rCxList.Body.data $S1); auditor01(dept2) APPROVE 含S1=$(Has-Id $rAuList.Body.data $S1)")

$rS2 = Invoke-Api -Method POST -Path '/shares' -Token $cd -Body @{ toDeptId = 3; dataType = 'ALARM'; dataIds = @($A_share); reason = '联调测试-共享被拒'; expireHours = 1 }
$S2 = if ($rS2.Status -eq 200) { [long]$rS2.Body.data } else { $null }
Track 'Shares' $S2
$rS2rej = if ($S2) { Invoke-Api -Method PUT -Path ("/shares/{0}/approve" -f $S2) -Token $cx -Body @{ approved = $false; note = '联调测试-拒绝' } } else { $null }
$rS2d = if ($S2) { Invoke-Api -Path ("/shares/{0}" -f $S2) -Token $cx } else { $null }
$rS2data = if ($S2) { Invoke-Api -Path ("/shares/{0}/data" -f $S2) -Token $cx } else { $null }
$rS2recv = if ($S2) { Invoke-Api -Method PUT -Path ("/shares/{0}/receive" -f $S2) -Token $cx } else { $null }
$ok89 = ($S2 -and $rS2rej.Status -eq 200 -and $rS2d.Body.data.status -eq 'REJECTED' -and $rS2data.Status -eq 400 -and $rS2data.Body.code -eq 1003 -and $rS2recv.Status -eq 400 -and $rS2recv.Body.code -eq 1003)
Expect '8.9' '审批拒绝 → REJECTED；拒绝后不可接收/查看数据' $ok89 ("S2 id=$S2 status=$($rS2d.Body.data.status); 查看数据=$(Short $rS2data); 接收=$(Short $rS2recv)")

# ======================================================================
# 9. 数据权限
# ======================================================================
Write-Host '=== 9. 数据权限 ===' -ForegroundColor Cyan
$rCdAlarms = Invoke-Api -Path '/alarms?pageNum=1&pageSize=100' -Token $cd
$cdIds = ItemIds $rCdAlarms.Body.data
$rCxAlarms = Invoke-Api -Path '/alarms?pageNum=1&pageSize=100' -Token $cx
$cxIds = ItemIds $rCxAlarms.Body.data
$ok91 = ($rCdAlarms.Status -eq 200 -and ($cdIds -contains $A_share) -and ($cdIds -contains $A_off) -and ($cdIds -notcontains $A_cx) -and $rCxAlarms.Status -eq 200 -and ($cxIds -contains $A_cx) -and ($cxIds -notcontains $A_share))
Expect '9.1' 'cd_director（本部门及以下）可见本部门警情、不可见城西（dept 3）警情' $ok91 ("cd_director 警情列表 total=$($rCdAlarms.Body.data.total) 含城东A_share=$(($cdIds -contains $A_share)) 含城西A_cx=$(($cdIds -contains $A_cx)); cx_director 列表 total=$($rCxAlarms.Body.data.total) 含A_cx=$(($cxIds -contains $A_cx))")

$rCdWestD = Invoke-Api -Path ("/alarms/{0}" -f $A_cx) -Token $cd
$rCdWestU = Invoke-Api -Method PUT -Path ("/alarms/{0}" -f $A_cx) -Token $cd -Body @{ title = '越权修改'; alarmType = 'DISPUTE'; alarmTime = $nowStr; address = '越权地址' }
$rCdWestDel = Invoke-Api -Method DELETE -Path ("/alarms/{0}" -f $A_cx) -Token $cd
Expect '9.2' 'cd_director 跨部门按 ID 访问/修改/删除城西警情 403' ($rCdWestD.Status -eq 403 -and $rCdWestU.Status -eq 403 -and $rCdWestDel.Status -eq 403) ("详情=$(Short $rCdWestD); 修改=$(Short $rCdWestU); 删除=$(Short $rCdWestDel)")

$rCdPchild = if ($pChildId) { Invoke-Api -Path ("/places/{0}" -f $pChildId) -Token $cd } else { $null }
$rCdPcx = if ($Pcx) { Invoke-Api -Path ("/places/{0}" -f $Pcx) -Token $cd } else { $null }
$rCdPlaces = Invoke-Api -Path '/places?pageNum=1&pageSize=100' -Token $cd
$cdPlaceIds = ItemIds $rCdPlaces.Body.data
$ok93 = ($pChildId -and $rCdPchild.Status -eq 200 -and ($cdPlaceIds -contains $pChildId) -and ($cdPlaceIds -notcontains $Pcx) -and $rCdPcx.Status -eq 403)
Expect '9.3' 'cd_director（本部门及以下）可见下级部门场所、不可见城西场所（列表与详情一致）' $ok93 ("下级部门场所 id=$pChildId 详情 HTTP $($rCdPchild.Status) 列表含=$(($cdPlaceIds -contains $pChildId)); 城西场所 id=$Pcx 详情=$(Short $rCdPcx) 列表含=$(($cdPlaceIds -contains $Pcx))")

$rO1AlarmsUn = Invoke-Api -Path ("/alarms?pageNum=1&pageSize=50&title={0}" -f (Enc $Titles.alarmUnhandled)) -Token $o1
$rO1UnD = Invoke-Api -Path ("/alarms/{0}" -f $A_un) -Token $o1
$rO1UnU = Invoke-Api -Method PUT -Path ("/alarms/{0}" -f $A_un) -Token $o1 -Body @{ title = '越权修改'; alarmType = 'SECURITY'; alarmTime = $nowStr; address = '越权地址' }
$rO1AlarmsAll = Invoke-Api -Path '/alarms?pageNum=1&pageSize=100' -Token $o1
$o1AlarmIds = ItemIds $rO1AlarmsAll.Body.data
$onlyOwn = $true
if ($o1AlarmIds.Count -gt 0) {
    foreach ($id in $o1AlarmIds) {
        $owner = DbScalar ("SELECT IFNULL(handle_user_id, 0) FROM biz_alarm WHERE id=$id")
        if ($owner -ne '3') { $onlyOwn = $false }
    }
}
$ok98 = ($rO1AlarmsUn.Status -eq 200 -and -not (Has-Id $rO1AlarmsUn.Body.data $A_un) -and $rO1UnD.Status -eq 403 -and $rO1UnU.Status -eq 403 -and $onlyOwn -and ($o1AlarmIds -notcontains $A_un) -and ($o1AlarmIds -notcontains $A_share))
Expect '9.8' 'officer01（仅本人）警情列表只含本人承办（handle_user_id=3）；同部门他人警情按 ID 访问/修改 403；列表与详情口径一致' $ok98 ("officer01 全量警情列表 total=$($rO1AlarmsAll.Body.data.total) ids=[$($o1AlarmIds -join ',')] 均本人承办=$onlyOwn; 同部门未承办警情 id=$A_un 列表不含=$(-not (Has-Id $rO1AlarmsUn.Body.data $A_un)), 详情=$(Short $rO1UnD), 修改=$(Short $rO1UnU)")

$rO2AlarmD = Invoke-Api -Path ("/alarms/{0}" -f $A_share) -Token $o2
$rO2AlarmList = Invoke-Api -Path ("/alarms?pageNum=1&pageSize=50&title={0}" -f (Enc $Titles.alarmShare)) -Token $o2
Expect '9.9' 'officer02（仅本人）看不到同部门他人承办/创建的警情（列表不含 + 详情 403 一致）' ($rO2AlarmD.Status -eq 403 -and $rO2AlarmList.Status -eq 200 -and -not (Has-Id $rO2AlarmList.Body.data $A_share)) ("officer02 详情=$(Short $rO2AlarmD); 列表 total=$($rO2AlarmList.Body.data.total) 含A_share=$(Has-Id $rO2AlarmList.Body.data $A_share)")

$rO1Case3 = if ($C3) { Invoke-Api -Path ("/cases/{0}" -f $C3) -Token $o1 } else { $null }
$rO2Case3 = if ($C3) { Invoke-Api -Path ("/cases/{0}" -f $C3) -Token $o2 } else { $null }
Expect '9.10' 'officer01 按 ID 访问同部门他人（officer02）承办案件 403；officer02 本人可访问' ($C3 -and $rO1Case3.Status -eq 403 -and $rO2Case3.Status -eq 200) ("案件C3(officerId=4) id=$C3; officer01 详情=$(Short $rO1Case3); officer02 详情=$(Short $rO2Case3)")
$rAnAlarms = Invoke-Api -Path '/alarms?pageNum=1&pageSize=100' -Token $an
$rAdmAlarmsCnt = Invoke-Api -Path '/alarms?pageNum=1&pageSize=1' -Token $admin
$anTotal = if ($rAnAlarms.Status -eq 200) { $rAnAlarms.Body.data.total } else { -1 }
$admTotal = if ($rAdmAlarmsCnt.Status -eq 200) { $rAdmAlarmsCnt.Body.data.total } else { -1 }
Expect '9.11' 'analyst01（角色 data_scope=1 全局只读）应能查看全部警情（与 admin 同口径）' ($rAnAlarms.Status -eq 200 -and $anTotal -eq $admTotal -and $admTotal -gt 0) ("analyst01 /alarms total=$anTotal (期望=admin 的 $admTotal)")

# ======================================================================
# 10. 预警引擎
# ======================================================================
Write-Host '=== 10. 预警引擎 ===' -ForegroundColor Cyan
$warnAlarmIds = @()
for ($i = 0; $i -lt 5; $i++) {
    $addr = if ($i -lt 3) { $Titles.alarmWarnAddrX } else { ("联调测试-预警地址Y{0}" -f $i) }
    $wb = @{ title = ($Titles.alarmWarnPrefix + ($i + 1)); alarmType = 'SECURITY'; alarmTime = $now.AddMinutes(-1).ToString('yyyy-MM-dd HH:mm:ss'); placeId = $Pw; address = $addr; source = 'PHONE_110'; level = 'IMPORTANT'; description = '联调测试-预警触发'; remark = '联调测试' }
    $rr = Invoke-Api -Method POST -Path '/alarms' -Token $cd -Body $wb
    if ($rr.Status -eq 200) { $id = [long]$rr.Body.data; $warnAlarmIds += $id; Track 'Alarms' $id } else { Write-Host ("预警警情创建失败: " + (Short $rr)) -ForegroundColor Red }
}
$rPwD = Invoke-Api -Path ("/places/{0}" -f $Pw) -Token $cd
Write-Host ("预警场景数据: 场所 Pw=$Pw alarmCount=$($rPwD.Body.data.alarmCount), 警情 ids=$($warnAlarmIds -join ',')")
$maxWarnIdBefore = [long](DbScalar "SELECT IFNULL(MAX(id),0) FROM warn_record")

$rScan1 = Invoke-Api -Method POST -Path '/warnings/records/scan' -Token $cd
$scan1Created = if ($rScan1.Status -eq 200) { [int]$rScan1.Body.data } else { -1 }
$newWarnRows = DbScalar ("SELECT CONCAT_WS('|', id, rule_code, IFNULL(dedup_key,''), status, dept_id, IFNULL(assignee_id,'NULL'), code) FROM warn_record WHERE id > $maxWarnIdBefore ORDER BY id")
$newWarns = @()
foreach ($line in ($newWarnRows -split '\r?\n')) {
    if ($line.Trim()) {
        $p = $line -split '\|'
        $newWarns += [pscustomobject]@{ id = [long]$p[0]; ruleCode = $p[1]; dedupKey = $p[2]; status = $p[3]; deptId = [int]$p[4]; assignee = $p[5]; code = $p[6] }
        Track 'WarnRecords' ([long]$p[0])
    }
}
$wPlace = @($newWarns | Where-Object { $_.ruleCode -eq 'PLACE_RISK_7D' })
$wCluster = @($newWarns | Where-Object { $_.ruleCode -eq 'ALARM_CLUSTER_6H' })
$wFreq = @($newWarns | Where-Object { $_.ruleCode -eq 'ALARM_FREQ_24H' })
$ok101 = ($rScan1.Status -eq 200 -and $wPlace.Count -ge 1 -and $wCluster.Count -ge 1 -and $wPlace[0].status -eq 'PENDING' -and $wCluster[0].deptId -eq 2)
Expect '10.1' '手动触发全量扫描：高风险场所(PLACE_RISK_7D)与同址聚集(ALARM_CLUSTER_6H)规则命中并落库' $ok101 ("POST /warnings/records/scan HTTP $($rScan1.Status) 新增=$scan1Created ($(Short $rScan1)); 新增记录=$($newWarns.Count) 条: $(($newWarns | ForEach-Object { $_.id.ToString() + ':' + $_.ruleCode + ':' + $_.deptId }) -join ', '); 24h警情总量规则命中=$($wFreq.Count)(当前24h警情不足30属预期)")

$rScan2 = Invoke-Api -Method POST -Path '/warnings/records/scan' -Token $cd
$scan2Created = if ($rScan2.Status -eq 200) { [int]$rScan2.Body.data } else { -1 }
$afterIds = DbScalar ("SELECT COUNT(*) FROM warn_record WHERE id > $maxWarnIdBefore")
$dedupRedis = @(Redis-Lines @('KEYS', 'warn:dedup:*'))
Expect '10.2' '同一周期重复扫描去重（不产生重复未结案预警）' ($rScan2.Status -eq 200 -and $scan2Created -eq 0 -and [int]$afterIds -eq $newWarns.Count -and $dedupRedis.Count -gt 0) ("第二次扫描=$(Short $rScan2) 新增=$scan2Created; DB 新增记录数=$afterIds (首次 $($newWarns.Count)); Redis warn:dedup:* 键数=$($dedupRedis.Count)")

# 自定义规则 CRUD + 启停 + 命中
$ruleCode = "LT_RULE_$RunTag"
$ruleBody = @{ code = $ruleCode; name = '联调测试-规则'; ruleType = 'ALARM_FREQ'; metricKey = 'TOTAL_ALARM_COUNT'; compareOp = 'GTE'; threshold = 1; timeWindowHours = 24; scopeType = 'ALL'; level = 'LOW'; cron = '0 0 0 1 1 ?'; dedupHours = 24; isEnabled = 1; sortOrder = 99; description = '联调测试规则'; remark = '联调测试' }
$rRuleC = Invoke-Api -Method POST -Path '/warnings/rules' -Token $admin -Body $ruleBody
$RuleId = if ($rRuleC.Status -eq 200) { [long]$rRuleC.Body.data } else { $null }
Track 'Rules' $RuleId
$rRuleD = if ($RuleId) { Invoke-Api -Path ("/warnings/rules/{0}" -f $RuleId) -Token $admin } else { $null }
$rRuleList = Invoke-Api -Path ("/warnings/rules?pageNum=1&pageSize=20") -Token $admin
$ruleBodyU = $ruleBody.Clone(); $ruleBodyU['name'] = '联调测试-规则改'
$rRuleU = if ($RuleId) { Invoke-Api -Method PUT -Path ("/warnings/rules/{0}" -f $RuleId) -Token $admin -Body $ruleBodyU } else { $null }
$rScan3 = Invoke-Api -Method POST -Path '/warnings/records/scan' -Token $cd
$ruleHit = if ($RuleId) { DbScalar ("SELECT COUNT(*) FROM warn_record WHERE rule_id=$RuleId AND status='PENDING'") } else { '0' }
if ($RuleId) {
    foreach ($wid in @((DbScalar ("SELECT IFNULL(GROUP_CONCAT(id),'') FROM warn_record WHERE rule_id=$RuleId")) -split ',')) {
        if ($wid -and $wid -ne '') { Track 'WarnRecords' ([long]$wid) }
    }
}
$rRuleT = if ($RuleId) { Invoke-Api -Method PUT -Path ("/warnings/rules/{0}/toggle?enabled=false" -f $RuleId) -Token $admin } else { $null }
$ok103 = ($RuleId -and $rRuleD.Status -eq 200 -and $rRuleList.Status -eq 200 -and $rRuleU.Status -eq 200 -and $rScan3.Status -eq 200 -and [int]$ruleHit -ge 1 -and $rRuleT.Status -eq 200)
Expect '10.3' '预警规则 CRUD + 启停 + 新规则扫描命中' $ok103 ("规则 id=$RuleId create=$(Short $rRuleC) detail=$(if($rRuleD){$rRuleD.Status}else{'-'}) update=$(if($rRuleU){$rRuleU.Status}else{'-'}); 自定义规则命中预警数=$ruleHit; 停用=$(if($rRuleT){Short $rRuleT}else{'-'})")

# 处置闭环
$Rc = if ($wCluster.Count -gt 0) { $wCluster[0].id } else { $null }
$Rp = if ($wPlace.Count -gt 0) { $wPlace[0].id } else { $null }
Write-Host ("处置闭环目标: R_cluster=$Rc, R_place=$Rp")
if ($Rc -and $Rp) {
    $rW1 = Invoke-Api -Method POST -Path ("/warnings/records/{0}/handle" -f $Rc) -Token $cd -Body @{ note = '未派发直接处理' }
    $rW2 = Invoke-Api -Method POST -Path ("/warnings/records/{0}/assign" -f $Rc) -Token $cx -Body @{ assigneeId = 3; note = '跨部门派发' }
    $rW3 = Invoke-Api -Path ("/warnings/records/{0}" -f $Rp) -Token $o1
    $rW4 = Invoke-Api -Method POST -Path ("/warnings/records/{0}/assign" -f $Rc) -Token $cd -Body @{ assigneeId = 3; note = '联调测试-派发给 officer01' }
    $rW5 = Invoke-Api -Method POST -Path ("/warnings/records/{0}/assign" -f $Rp) -Token $cd -Body @{ assigneeId = 3; note = '联调测试-派发给 officer01' }
    $ok104 = ($rW1.Status -eq 400 -and $rW1.Body.code -eq 1003 -and $rW2.Status -eq 403 -and $rW3.Status -eq 403 -and $rW4.Status -eq 200 -and $rW5.Status -eq 200)
    Expect '10.4' '预警派发校验：未派发不可处理(1003)、跨部门派发 403、未派发时非承办人详情 403、正常派发 PENDING→ASSIGNED' $ok104 ("未派发handle=$(Short $rW1); 跨部门assign=$(Short $rW2); 未派发时officer01详情=$(Short $rW3); assign Rc=$(Short $rW4), Rp=$(Short $rW5)")

    $rW6 = Invoke-Api -Method POST -Path ("/warnings/records/{0}/assign" -f $Rc) -Token $cd -Body @{ assigneeId = 4; note = '重复派发' }
    $rW7 = Invoke-Api -Method POST -Path ("/warnings/records/{0}/handle" -f $Rc) -Token $o2 -Body @{ note = '非承办人接单' }
    $rW8 = Invoke-Api -Method POST -Path ("/warnings/records/{0}/handle" -f $Rc) -Token $cd -Body @{ note = '非承办人接单' }
    $rW9 = Invoke-Api -Method POST -Path ("/warnings/records/{0}/handle" -f $Rc) -Token $o1 -Body @{ note = '联调测试-已核查处置' }
    $rW9d = Invoke-Api -Path ("/warnings/records/{0}" -f $Rc) -Token $o1
    $ok105 = ($rW6.Status -eq 400 -and $rW6.Body.code -eq 1003 -and $rW7.Status -eq 403 -and $rW8.Status -eq 403 -and $rW9.Status -eq 200 -and $rW9d.Status -eq 200 -and $rW9d.Body.data.status -eq 'PROCESSING')
    Expect '10.5' '预警接单：重复派发/非承办人(同部门 officer02、派发人 cd_director)接单被拒；承办人 officer01 接单 ASSIGNED→PROCESSING' $ok105 ("重复派发=$(Short $rW6); officer02 接单=$(Short $rW7); cd_director 接单=$(Short $rW8); officer01 接单=$(Short $rW9) -> status=$($rW9d.Body.data.status) handleUserId=$($rW9d.Body.data.handleUserId); officer01 可见详情=HTTP $($rW9d.Status)")

    $rW10 = Invoke-Api -Method POST -Path ("/warnings/records/{0}/submit-review" -f $Rc) -Token $o1 -Body @{ note = '联调测试-提交复核' }
    $rW11 = Invoke-Api -Method POST -Path ("/warnings/records/{0}/review" -f $Rc) -Token $o1 -Body @{ approved = $true; note = '承办人自审' }
    $rW12 = Invoke-Api -Method POST -Path ("/warnings/records/{0}/close" -f $Rc) -Token $cd -Body @{ note = '未复核直接关闭' }
    $rW13 = Invoke-Api -Method POST -Path ("/warnings/records/{0}/review" -f $Rc) -Token $cd -Body @{ approved = $true; note = '联调测试-复核通过' }
    $rW13d = Invoke-Api -Path ("/warnings/records/{0}" -f $Rc) -Token $cd
    $rW14 = Invoke-Api -Method POST -Path ("/warnings/records/{0}/close" -f $Rc) -Token $cd -Body @{ note = '联调测试-关闭' }
    $rW14d = Invoke-Api -Path ("/warnings/records/{0}" -f $Rc) -Token $cd
    $ok106 = ($rW10.Status -eq 200 -and $rW11.Status -eq 403 -and $rW12.Status -eq 400 -and $rW12.Body.code -eq 1003 -and $rW13.Status -eq 200 -and $rW13d.Body.data.status -eq 'RESOLVED' -and $null -ne $rW13d.Body.data.resolveTime -and $rW14.Status -eq 200 -and $rW14d.Body.data.status -eq 'CLOSED')
    Expect '10.6' '预警复核与关闭：REVIEWING→RESOLVED→CLOSED；承办人自审/未复核直接关闭被拒' $ok106 ("submit-review=$(Short $rW10); officer01 自审=$(Short $rW11); 未复核 close=$(Short $rW12); review approved=$(Short $rW13) -> status=$($rW13d.Body.data.status); close=$(Short $rW14) -> status=$($rW14d.Body.data.status)")

    $logs = if ($rW14d.Status -eq 200 -and $rW14d.Body.data.handleLogs) { @($rW14d.Body.data.handleLogs) } else { @() }
    $actions = @($logs | ForEach-Object { $_.action })
    $expected = @('CREATE', 'ASSIGN', 'HANDLE', 'SUBMIT_REVIEW', 'REVIEW_PASS', 'CLOSE')
    $logsOk = (($actions -join ',') -eq ($expected -join ','))
    Expect '10.7' '预警详情 handleLogs 完整（CREATE→ASSIGN→HANDLE→SUBMIT_REVIEW→REVIEW_PASS→CLOSE）' $logsOk ("handleLogs actions=[$($actions -join ' → ')], 条数=$($logs.Count), 与期望一致=$logsOk")

    $rP1h = Invoke-Api -Method POST -Path ("/warnings/records/{0}/handle" -f $Rp) -Token $o1 -Body @{ note = '处置中' }
    $rP2h = Invoke-Api -Method POST -Path ("/warnings/records/{0}/submit-review" -f $Rp) -Token $o1 -Body @{ note = '首次提交' }
    $rP3h = Invoke-Api -Method POST -Path ("/warnings/records/{0}/review" -f $Rp) -Token $cd -Body @{ approved = $false; note = '退回补充' }
    $rP3d = Invoke-Api -Path ("/warnings/records/{0}" -f $Rp) -Token $cd
    $rP4h = Invoke-Api -Method POST -Path ("/warnings/records/{0}/submit-review" -f $Rp) -Token $o1 -Body @{ note = '补充后重新提交' }
    $rP5h = Invoke-Api -Method POST -Path ("/warnings/records/{0}/review" -f $Rp) -Token $cd -Body @{ approved = $true; note = '复核通过' }
    $rP6h = Invoke-Api -Method POST -Path ("/warnings/records/{0}/close" -f $Rp) -Token $cd -Body @{ note = '关闭' }
    $rP6d = Invoke-Api -Path ("/warnings/records/{0}" -f $Rp) -Token $cd
    $pActions = if ($rP6d.Status -eq 200 -and $rP6d.Body.data.handleLogs) { @($rP6d.Body.data.handleLogs | ForEach-Object { $_.action }) } else { @() }
    $ok108 = ($rP1h.Status -eq 200 -and $rP2h.Status -eq 200 -and $rP3h.Status -eq 200 -and $rP3d.Body.data.status -eq 'PROCESSING' -and $rP4h.Status -eq 200 -and $rP5h.Status -eq 200 -and $rP6h.Status -eq 200 -and $rP6d.Body.data.status -eq 'CLOSED')
    Expect '10.8' '预警复核退回 REVIEWING→PROCESSING→重新提交→复核通过→RESOLVED→CLOSED（流水完整）' $ok108 ("handle HTTP $($rP1h.Status) → submit-review HTTP $($rP2h.Status) → review(退回) HTTP $($rP3h.Status) status=$($rP3d.Body.data.status) → 再提交 HTTP $($rP4h.Status) → 复核通过 HTTP $($rP5h.Status) → close HTTP $($rP6h.Status) status=$($rP6d.Body.data.status); 流水=[$($pActions -join ' → ')]")

    $rW15 = Invoke-Api -Method POST -Path ("/warnings/records/{0}/assign" -f $Rc) -Token $cd -Body @{ assigneeId = 3; note = '已关闭再派发' }
    Expect '10.9' '已关闭预警再派发被拒（1003）' ($rW15.Status -eq 400 -and $rW15.Body.code -eq 1003) (Short $rW15)

    $rO2Warn = Invoke-Api -Path '/warnings/records?pageNum=1&pageSize=50' -Token $o2
    $rO2WarnD = Invoke-Api -Path ("/warnings/records/{0}" -f $Rc) -Token $o2
    Expect '10.10' 'officer02（仅本人）预警列表不含非本人承办记录，详情 403' ($rO2Warn.Status -eq 200 -and -not (Has-Id $rO2Warn.Body.data $Rc) -and $rO2WarnD.Status -eq 403) ("officer02 预警列表 total=$($rO2Warn.Body.data.total) 含Rc=$(Has-Id $rO2Warn.Body.data $Rc); 详情=$(Short $rO2WarnD)")
} else {
    Add-Result '10.4' '预警处置闭环' '阻塞' '未命中预警记录，无法执行处置闭环'
}

# 10.11 SSE
$sseOut = ''
try {
    $sseUrl = $BaseUrl + '/warnings/stream?token=' + $script:T['admin']
    $sseOut = (& curl.exe -s -N -m 4 $sseUrl 2>&1 | Out-String)
} catch { $sseOut = '' }
$sseFlat = ($sseOut -replace '\s+', ' ')
$sseConnected = ($sseOut -match 'connected')
Expect '10.11' 'SSE GET /warnings/stream?token=... 收到 connected 事件' $sseConnected ("curl -N -m 4 输出片段: " + $sseFlat.Substring(0, [Math]::Min(160, $sseFlat.Length)))
$rSseNoAuth = Invoke-Api -Path '/warnings/stream'
Expect '10.12' 'SSE 未登录访问返回 401' ($rSseNoAuth.Status -eq 401) (Short $rSseNoAuth)

# ======================================================================
# 11. 统计与驾驶舱
# ======================================================================
Write-Host '=== 11. 统计与驾驶舱 ===' -ForegroundColor Cyan
$rDash = Invoke-Api -Path '/dashboard/overview' -Token $admin -TimeoutSec 60
$d = if ($rDash.Status -eq 200) { $rDash.Body.data } else { $null }
$need = @('totalAlarms', 'todayAlarms', 'pendingAlarms', 'totalCases', 'ongoingCases', 'totalPersons', 'keyPersons', 'totalPlaces', 'highRiskPlaces', 'totalItems', 'pendingWarnings', 'recentAlarms', 'recentWarnings', 'trend7d', 'alarmTypeDist', 'caseStatusDist')
$missing = @()
if ($d) { foreach ($n in $need) { if (-not ($d.PSObject.Properties.Name -contains $n)) { $missing += $n } } } else { $missing = $need }
$shapeOk = ($d -and @($d.recentAlarms).Count -le 10 -and @($d.recentWarnings).Count -le 5 -and @($d.trend7d).Count -eq 7)
Expect '11.1' '/dashboard/overview 契约字段齐全与结构正确' ($rDash.Status -eq 200 -and $missing.Count -eq 0 -and $shapeOk) ("HTTP $($rDash.Status), 缺失字段=[$($missing -join ',')]; totalAlarms=$($d.totalAlarms) todayAlarms=$($d.todayAlarms) pendingAlarms=$($d.pendingAlarms) totalCases=$($d.totalCases) ongoingCases=$($d.ongoingCases) totalPersons=$($d.totalPersons) keyPersons=$($d.keyPersons) totalPlaces=$($d.totalPlaces) highRiskPlaces=$($d.highRiskPlaces) totalItems=$($d.totalItems) pendingWarnings=$($d.pendingWarnings); recentAlarms=$(@($d.recentAlarms).Count) recentWarnings=$(@($d.recentWarnings).Count) trend7d=$(@($d.trend7d).Count)")

$dashKeys1 = @(Redis-Lines @('KEYS', 'cache:dashboard:*'))
$ttl1 = if ($dashKeys1.Count -gt 0) { [int](@(Redis-Lines @('TTL', $dashKeys1[0])))[0] } else { -1 }
Start-Sleep -Milliseconds 1600
$rDash2 = Invoke-Api -Path '/dashboard/overview' -Token $admin
$ttl2 = if ($dashKeys1.Count -gt 0) { [int](@(Redis-Lines @('TTL', $dashKeys1[0])))[0] } else { -1 }
$ok112 = ($dashKeys1.Count -ge 1 -and $ttl1 -gt 0 -and $ttl2 -gt 0 -and $ttl2 -lt $ttl1 -and $rDash2.Status -eq 200 -and $rDash2.Body.data.totalAlarms -eq $d.totalAlarms)
Expect '11.2' '驾驶舱缓存命中（Redis cache:dashboard:*，二次请求 TTL 递减）' $ok112 ("缓存键: $($dashKeys1 -join ', '); 首次 TTL=$($ttl1)s → 1.6s 后二次请求 TTL=$($ttl2)s; 两次 totalAlarms 相同=$($rDash2.Body.data.totalAlarms -eq $d.totalAlarms)")

$rDashCd = Invoke-Api -Path '/dashboard/overview' -Token $cd -TimeoutSec 60
$rDashCx = Invoke-Api -Path '/dashboard/overview' -Token $cx -TimeoutSec 60
$rDashO1 = Invoke-Api -Path '/dashboard/overview' -Token $o1 -TimeoutSec 60
$rDashAn = Invoke-Api -Path '/dashboard/overview' -Token $an -TimeoutSec 60
$nAdmin = [int]$d.totalAlarms; $nCd = [int]$rDashCd.Body.data.totalAlarms; $nCx = [int]$rDashCx.Body.data.totalAlarms; $nO1 = [int]$rDashO1.Body.data.totalAlarms; $nAn = [int]$rDashAn.Body.data.totalAlarms
$dashKeysAll = @(Redis-Lines @('KEYS', 'cache:dashboard:*'))
$ok113 = ($rDashCd.Status -eq 200 -and $rDashCx.Status -eq 200 -and $rDashO1.Status -eq 200 -and $rDashAn.Status -eq 200 -and $nAdmin -gt $nCd -and $nCd -gt 0 -and $nCx -ge 1 -and $nCx -lt $nAdmin -and $nO1 -lt $nCd -and $nAn -eq $nAdmin -and $dashKeysAll.Count -ge 2)
Expect '11.3' '数据权限对统计生效（不同账号 totalAlarms 不同）且缓存按数据范围隔离' $ok113 ("totalAlarms: admin=$nAdmin, cd_director=$nCd, cx_director=$nCx, officer01=$nO1, analyst01=$nAn(全量=admin); Redis 缓存键数=$($dashKeysAll.Count): $($dashKeysAll -join ', ')")

$rDashRefresh = Invoke-Api -Method POST -Path '/dashboard/refresh' -Token $admin
$cleared = if ($rDashRefresh.Status -eq 200) { [int]$rDashRefresh.Body.data } else { -1 }
$dashKeysAfter = @(Redis-Lines @('KEYS', 'cache:dashboard:*'))
Expect '11.4' 'POST /dashboard/refresh 清理缓存' ($rDashRefresh.Status -eq 200 -and $cleared -ge 1 -and $dashKeysAfter.Count -eq 0) ("$(Short $rDashRefresh) 清理键数=$cleared; 清理后 cache:dashboard:* 剩余 $($dashKeysAfter.Count) 个")
$rDashRefresh2 = Invoke-Api -Method POST -Path '/dashboard/refresh' -Token $admin
Expect '11.5' '/dashboard/refresh 5 秒内二次调用触发限流（429）' ($rDashRefresh2.Status -eq 429) (Short $rDashRefresh2)

$analysisPaths = @(
    @{ Key = 'alarm-type'; Path = '/analysis/alarm-type' },
    @{ Key = 'case-status'; Path = '/analysis/case-status' },
    @{ Key = 'monthly-trend'; Path = '/analysis/monthly-trend?months=6' },
    @{ Key = 'person-type'; Path = '/analysis/person-type' },
    @{ Key = 'place-risk'; Path = '/analysis/place-risk' },
    @{ Key = 'dept-alarm'; Path = '/analysis/dept-alarm' },
    @{ Key = 'report-overview'; Path = '/analysis/report/overview' }
)
$anSummary = @()
$anOk = $true
foreach ($ap in $analysisPaths) {
    $ra = Invoke-Api -Path $ap.Path -Token $admin -TimeoutSec 60
    $shape = if ($ra.Status -ne 200) { 'ERR:' + (Short $ra) } elseif ($ap.Key -eq 'report-overview') { if ($ra.Body.data) { 'OBJ' } else { 'NULL' } } else { "N=$(@($ra.Body.data).Count)" }
    if ($ra.Status -ne 200 -or $shape -eq 'NULL' -or $shape -like 'ERR*') { $anOk = $false }
    $anSummary += ("{0}:HTTP {1}/{2}" -f $ap.Key, $ra.Status, $shape)
}
Expect '11.6' '/analysis/* 全部接口（admin）' $anOk ($anSummary -join '; ')

$rAnCd = Invoke-Api -Path '/analysis/alarm-type' -Token $cd
$rAnAdmT = Invoke-Api -Path '/analysis/alarm-type' -Token $admin
$sAdm = (@($rAnAdmT.Body.data) | Measure-Object -Property value -Sum).Sum
$sCd = (@($rAnCd.Body.data) | Measure-Object -Property value -Sum).Sum
$ok117 = ($rAnAdmT.Status -eq 200 -and $rAnCd.Status -eq 200 -and [int]$sAdm -eq $nAdmin -and [int]$sCd -eq $nCd -and [int]$sAdm -gt [int]$sCd)
Expect '11.7' '/analysis/alarm-type 数据权限生效（admin 合计 > cd_director 合计，且与 overview 一致）' $ok117 ("admin 分布合计=$([int]$sAdm) (overview totalAlarms=$nAdmin); cd_director 分布合计=$([int]$sCd) (overview totalAlarms=$nCd)")

$rRepAn = Invoke-Api -Path '/analysis/report/overview' -Token $an
$repFieldCnt = if ($rRepAn.Status -eq 200 -and $rRepAn.Body.data) { @($rRepAn.Body.data.PSObject.Properties).Count } else { 0 }
Expect '11.8' 'analyst01 可访问综合分析报表 /analysis/report/overview' ($rRepAn.Status -eq 200 -and $repFieldCnt -gt 0) ("HTTP $($rRepAn.Status), 字段数=$repFieldCnt")

# ======================================================================
# 12. 接口防护
# ======================================================================
Write-Host '=== 12. 接口防护 ===' -ForegroundColor Cyan
$rateStatuses = @()
$outRate = Join-Path $WorkDir 'alarm-export-rate.xlsx'
$lastRate = $null
for ($i = 1; $i -le 6; $i++) {
    $rr = Invoke-Api -Path ("/alarms/export?title={0}" -f (Enc $Titles.alarmExportEdited)) -Token $admin -OutFile $outRate
    if ($i -eq 6) { $lastRate = $rr }
    $rateStatuses += $rr.Status
}
$ok121 = (($rateStatuses[0..4] -notcontains 429) -and $rateStatuses[5] -eq 429 -and $lastRate.Body.code -eq 429)
Expect '12.1' '导出接口 @RateLimit（admin 连续 6 次 /alarms/export，第 6 次 429）' $ok121 ("6 次请求状态: $($rateStatuses -join ','); 第 6 次响应: $(Short $lastRate)")

$repeatBody = @{ title = $Titles.alarmRepeat; alarmType = 'OTHER'; alarmTime = $nowStr; address = '联调测试-重复提交地址'; source = 'OTHER'; level = 'NORMAL'; description = '联调测试-重复提交'; remark = '联调测试' }
$rRep1 = Invoke-Api -Method POST -Path '/alarms' -Token $cd -Body $repeatBody
if ($rRep1.Status -eq 200) { Track 'Alarms' ([long]$rRep1.Body.data) }
$rRep2 = Invoke-Api -Method POST -Path '/alarms' -Token $cd -Body $repeatBody
Expect '12.2' '新增接口 @RepeatSubmit（同一用户 5 秒内重复提交同一请求 1007）' ($rRep1.Status -eq 200 -and $rRep2.Status -eq 400 -and $rRep2.Body.code -eq 1007) ("首次=$(Short $rRep1); 5 秒内重复提交=$(Short $rRep2)")

Start-Sleep -Milliseconds 1200
$plainLeakPerson = DbScalar ("SELECT COUNT(*) FROM sys_oper_log WHERE IFNULL(oper_param,'') LIKE '%$id1%' OR IFNULL(oper_param,'') LIKE '%$ph1%' OR IFNULL(json_result,'') LIKE '%$id1%' OR IFNULL(json_result,'') LIKE '%$ph1%'")
$plainLeakAlarm = DbScalar ("SELECT COUNT(*) FROM sys_oper_log WHERE IFNULL(oper_param,'') LIKE '%$alarmPhone%' OR IFNULL(json_result,'') LIKE '%$alarmPhone%'")
$personCreateLogged = [int](DbScalar "SELECT COUNT(*) FROM sys_oper_log WHERE method LIKE 'PersonController.create%'")
$personCreateParamEmpty = [int](DbScalar "SELECT COUNT(*) FROM sys_oper_log WHERE method LIKE 'PersonController.create%' AND (oper_param IS NULL OR oper_param='')")
$alarmCreateLogged = [int](DbScalar "SELECT COUNT(*) FROM sys_oper_log WHERE method LIKE 'AlarmController.create%'")
$alarmCreateParamEmpty = [int](DbScalar "SELECT COUNT(*) FROM sys_oper_log WHERE method LIKE 'AlarmController.create%' AND (oper_param IS NULL OR oper_param='')")
$ok123 = ([int]$plainLeakPerson -eq 0 -and [int]$plainLeakAlarm -eq 0 -and $personCreateLogged -ge 3 -and $personCreateLogged -eq $personCreateParamEmpty -and $alarmCreateLogged -ge 5 -and $alarmCreateLogged -eq $alarmCreateParamEmpty)
Expect '12.3' '操作审计日志对敏感入参不记录/已脱敏（人员/警情新增 oper_param 为空，全表无明文证件/手机号）' $ok123 ("sys_oper_log 人员新增记录=$personCreateLogged (oper_param 为空=$personCreateParamEmpty); 警情新增记录=$alarmCreateLogged (oper_param 为空=$alarmCreateParamEmpty); 明文证件/手机号泄漏行数 person=$plainLeakPerson alarm=$plainLeakAlarm")

# ======================================================================
# 13. 数据库迁移
# ======================================================================
Write-Host '=== 13. 数据库迁移 ===' -ForegroundColor Cyan
$flyway = DbScalar "SELECT GROUP_CONCAT(version ORDER BY installed_rank) FROM flyway_schema_history WHERE success=1"
$idx = DbScalar "SELECT GROUP_CONCAT(DISTINCT INDEX_NAME ORDER BY INDEX_NAME) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA='smart_police' AND INDEX_NAME IN ('idx_case_place','idx_alarm_handle_user')"
$ok13 = ($flyway -eq '1,2,3' -and (($idx -split ',') -contains 'idx_case_place') -and (($idx -split ',') -contains 'idx_alarm_handle_user'))
Expect '13.1' 'Flyway 已应用到 V3，且 idx_case_place、idx_alarm_handle_user 存在' $ok13 ("flyway_schema_history 成功版本=[$flyway]; 索引=[$idx]")

# ======================================================================
# 14. 错误处理
# ======================================================================
Write-Host '=== 14. 错误处理 ===' -ForegroundColor Cyan
$e404 = @()
foreach ($p in @('/alarms/99999999', '/places/99999999', '/persons/99999999', '/cases/99999999', '/items/99999999', '/shares/99999999', '/warnings/records/99999999')) {
    $re = Invoke-Api -Path $p -Token $admin
    $e404 += ("{0}={1}" -f ($p -replace '/\d+$', ''), $re.Status)
}
$all404 = (@($e404 | Where-Object { $_ -notlike '*=404' })).Count -eq 0
Expect '14.1' '不存在的 ID 返回 404' $all404 ($e404 -join ', ')

$rVal1 = Invoke-Api -Method POST -Path '/places' -Token $admin -Body @{}
$rVal2 = Invoke-Api -Method POST -Path '/persons' -Token $cd -Body @{ name = '联调测试-非法证件'; personType = 'CITIZEN'; idNumber = '123' }
$rVal3 = Invoke-Api -Method POST -Path '/persons' -Token $cd -Body @{ name = '联调测试-非法手机'; personType = 'CITIZEN'; phone = '12345' }
$rVal4 = Invoke-Api -Path '/alarms/abc' -Token $admin
$ok142 = ($rVal1.Status -eq 400 -and (Short $rVal1) -match '场所名称不能为空' -and $rVal2.Status -eq 400 -and (Short $rVal2) -match '身份证号格式不正确' -and $rVal3.Status -eq 400 -and (Short $rVal3) -match '手机号格式不正确' -and $rVal4.Status -eq 400)
Expect '14.2' '参数校验失败返回 400 且提示明确' $ok142 ("空场所=$(Short $rVal1); 非法证件=$(Short $rVal2); 非法手机=$(Short $rVal3); 路径类型错误=$(Short $rVal4)")

$r403a = Invoke-Api -Method POST -Path '/places' -Token $o1 -Body @{ name = '越权'; placeType = 'OTHER'; address = 'x' }
$r403b = Invoke-Api -Method POST -Path '/alarms' -Token $an -Body @{ title = '越权'; alarmType = 'OTHER'; alarmTime = $nowStr; address = 'x' }
$r403c = Invoke-Api -Path '/system/users?pageNum=1&pageSize=5' -Token $o1
Expect '14.3' '无权限返回 403' ($r403a.Status -eq 403 -and $r403b.Status -eq 403 -and $r403c.Status -eq 403) ("officer01 新增场所=$(Short $r403a); analyst01 新增警情=$(Short $r403b); officer01 访问用户管理=$(Short $r403c)")

$r401a = Invoke-Api -Path '/alarms?pageNum=1&pageSize=5'
$r401b = Invoke-Api -Path '/alarms?pageNum=1&pageSize=5' -Token 'invalid.token.value'
Expect '14.4' '未登录/无效令牌返回 401' ($r401a.Status -eq 401 -and $r401b.Status -eq 401) ("无令牌=$(Short $r401a); 无效令牌=$(Short $r401b)")

# ======================================================================
# 1(续). 登出、锁定、登录限流
# ======================================================================
Write-Host '=== 1(续). 认证安全 ===' -ForegroundColor Cyan
$rLogout = Invoke-Api -Method POST -Path '/auth/logout' -Token $script:T['temp']
$rOldInfo = Invoke-Api -Path '/auth/info' -Token $script:T['temp']
Expect '1.7' '退出登录后旧令牌立即失效（401）' ($rLogout.Status -eq 200 -and $rOldInfo.Status -eq 401) ("POST /auth/logout $(Short $rLogout); 旧令牌再调 /auth/info=$(Short $rOldInfo)")

Wait-LoginWindow
$wrongRes = @()
for ($i = 1; $i -le 5; $i++) {
    $rw = Login -User $tempUser -Pass ('WrongPass' + $i)
    $wrongRes += $rw
}
$rw6 = Login -User $tempUser -Pass $tempPassReset
$failVal = Redis-Lines @('GET', ('auth:fail:' + $tempUser))
$failTtl = Redis-Lines @('TTL', ('auth:fail:' + $tempUser))
$wrongMsgOk = $true
for ($i = 0; $i -lt 4; $i++) { if ($wrongRes[$i].Body.code -ne 1004 -or ($wrongRes[$i].Body.message -notmatch ('剩余可尝试 ' + (4 - $i) + ' 次'))) { $wrongMsgOk = $false } }
Expect '1.2' '错误密码返回 1004 并提示剩余次数' ($wrongRes[0].Status -eq 400 -and $wrongRes[0].Body.code -eq 1004 -and $wrongMsgOk) ("第 1~4 次: HTTP $($wrongRes[0].Status) code=$($wrongRes[0].Body.code) 剩余次数提示递减=$wrongMsgOk (首次: $($wrongRes[0].Body.message))")

$lock5 = ($wrongRes[4].Body.code -eq 1004 -and $wrongRes[4].Body.message -match '锁定')
$lock6 = ($rw6.Status -eq 400 -and $rw6.Body.code -eq 1005)
Expect '1.3' '连续 5 次失败锁定账号（第 5 次锁定提示，第 6 次正确密码也被拒 1005）' ($lock5 -and $lock6) ("第 5 次: $(Short $wrongRes[4]); 第 6 次(正确密码): $(Short $rw6); Redis auth:fail:*=$($failVal -join '') TTL=$($failTtl -join '')s")

$rateLogin = @()
for ($i = 1; $i -le 6; $i++) {
    $rl = Login -User 'lt_not_exist_user' -Pass 'badpass'
    $rateLogin += $rl
}
$lastLogin429 = $rateLogin[$rateLogin.Count - 1]
$got429Idx = -1
for ($i = 0; $i -lt $rateLogin.Count; $i++) { if ($rateLogin[$i].Status -eq 429) { $got429Idx = $i + 1; break } }
Expect '1.8' '登录接口 IP 限流（@RateLimit 10 次/60 秒，第 11 次 429）' ($got429Idx -gt 0 -and $lastLogin429.Status -eq 429 -and $lastLogin429.Body.code -eq 429) ("本次窗口前 6 次(锁定测试) + 后续 6 次中第 $got429Idx 次触发限流: $(Short $lastLogin429)")

} catch {
    Write-Host ("脚本异常终止: " + $_.Exception.Message) -ForegroundColor Red
    Write-Host $_.ScriptStackTrace -ForegroundColor DarkRed
    Add-Result 'SCRIPT' '脚本异常' '失败' $_.Exception.Message
} finally {
    try { Cleanup-All } catch { Write-Host ("清理异常: " + $_.Exception.Message) -ForegroundColor Red }
}

Write-Host ''
Write-Host '================ 测试结果汇总 ================' -ForegroundColor Cyan
$script:Results | Sort-Object No | Format-Table No, Status, Name -AutoSize | Out-String -Width 200 | Write-Host
$pass = @($script:Results | Where-Object { $_.Status -eq '通过' }).Count
$fail = @($script:Results | Where-Object { $_.Status -eq '失败' }).Count
$blocked = @($script:Results | Where-Object { $_.Status -eq '阻塞' }).Count
Write-Host ("合计 {0} 项：通过 {1}，失败 {2}，阻塞 {3}" -f $script:Results.Count, $pass, $fail, $blocked) -ForegroundColor Cyan
if ($fail -gt 0) {
    Write-Host '失败用例明细:' -ForegroundColor Red
    $script:Results | Where-Object { $_.Status -eq '失败' } | ForEach-Object { Write-Host ("  [{0}] {1} :: {2}" -f $_.No, $_.Name, $_.Evidence) -ForegroundColor Red }
}
