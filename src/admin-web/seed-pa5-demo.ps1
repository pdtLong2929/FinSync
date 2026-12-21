param(
    [Parameter(Mandatory)][string]$CredentialFile,
    [string]$Backend = 'http://127.0.0.1:18086'
)

$ErrorActionPreference = 'Stop'
if ($Backend -notmatch '^http://127\.0\.0\.1:[0-9]{2,5}$') {
    throw 'Demo seed only supports a dedicated localhost QA backend.'
}
if ($CredentialFile -notlike '*.private.json') { throw 'Name the credential output with a .private.json suffix.' }
if (Test-Path -LiteralPath $CredentialFile) { throw 'Choose a new private credential file.' }
if (!$env:FINSYNC_QA_ADMIN_EMAIL -or !$env:FINSYNC_QA_ADMIN_PASSWORD) {
    throw 'Set QA admin credentials in the shell environment first.'
}

function Invoke-Pa5($Method, $Path, $Payload = $null, $Token = $null) {
    $options = @{ Uri = "$Backend/api/v1/$Path"; Method = $Method; TimeoutSec = 15 }
    if ($Token) { $options.Headers = @{ Authorization = "Bearer $Token" } }
    if ($null -ne $Payload) {
        $options.ContentType = 'application/json'
        $options.Body = ConvertTo-Json -InputObject $Payload -Depth 8 -Compress
    }
    try { Invoke-RestMethod @options }
    catch { throw "$Method ${Path}: $($_.ErrorDetails.Message)" }
}

$suffix = [guid]::NewGuid().ToString('N').Substring(0, 8)
$owner = @{ email = "pa5-danang-$suffix@example.test"; password = "Pa5!" + [guid]::NewGuid().ToString('N'); displayName = 'An · Demo host' }
$target = @{ email = "pa5-lock-$suffix@example.test"; password = "Pa5!" + [guid]::NewGuid().ToString('N'); displayName = 'QA account · Lock and unlock' }
$admin = Invoke-Pa5 POST 'auth/login' @{
    email = $env:FINSYNC_QA_ADMIN_EMAIL; password = $env:FINSYNC_QA_ADMIN_PASSWORD
    clientType = 'ADMIN_WEB'; deviceLabel = 'PA5 rehearsal setup'
}
$adminToken = $admin.accessToken
try {
    Invoke-Pa5 GET 'admin/telemetry' $null $adminToken | Out-Null
    Invoke-Pa5 POST 'auth/register' $owner | Out-Null
    Invoke-Pa5 POST 'auth/register' $target | Out-Null
    $session = Invoke-Pa5 POST 'auth/login' @{
        email = $owner.email; password = $owner.password; clientType = 'MOBILE'; deviceLabel = 'PA5 rehearsal setup'
    }
    $token = $session.accessToken
    try {
        $group = Invoke-Pa5 POST 'groups' @{
            name = 'Da Nang Weekend'
            description = 'PA5 demo: two shared expenses and a simplified repayment plan.'
            currencyCode = 'VND'; guestMemberNames = @('Linh', 'Minh')
        } $token
        $groupId = $group.id
        $today = Get-Date -Format 'yyyy-MM-dd'
        $members = $group.members
        $hostMember = $members | Where-Object role -EQ 'OWNER'
        $linh = $members | Where-Object displayName -EQ 'Linh'
        $categories = Invoke-Pa5 GET 'categories?type=EXPENSE' $null $token
        $category = $categories | Where-Object name -EQ 'Food' | Select-Object -First 1
        if (!$category) { $category = $categories[0] }
        $shares = @($members | ForEach-Object { @{ memberId = [string]$_.id; inputValue = $null } })
        $samples = @(
            @{ title = 'Seafood dinner'; amount = 300001; payer = $hostMember.id },
            @{ title = 'Breakfast and coffee'; amount = 90000; payer = $linh.id }
        )
        foreach ($sample in $samples) {
            $expense = Invoke-Pa5 POST "groups/$groupId/expenses" @{
                requestId = [guid]::NewGuid().ToString(); categoryId = [string]$category.id; title = $sample.title
                amount = $sample.amount; paidByMemberId = [string]$sample.payer; expenseDate = $today
                fundingSource = 'MEMBERS'; splitMode = 'EQUAL'; splits = $shares
            } $token
            if (($expense.splits | Measure-Object -Property amount -Sum).Sum -ne $sample.amount) {
                throw 'The server split does not conserve the original amount.'
            }
        }
        $debts = Invoke-Pa5 GET "groups/$groupId/debts" $null $token
        if ($debts.simplifiedTransfers.Count -ne 2 -or
            ($debts.memberBalances | Measure-Object -Property netBalance -Sum).Sum -ne 0) {
            throw 'Unexpected simplified debt plan.'
        }
        $labels = @{}
        foreach ($member in $members) { $labels[$member.id] = $member.displayName }
        $plan = @($debts.simplifiedTransfers | ForEach-Object {
            @{ from = $labels[$_.fromMemberId]; to = $labels[$_.toMemberId]; amount = $_.amount }
        })
        $rates = Invoke-Pa5 GET 'admin/exchange-rates?baseCurrency=USD&targetCurrency=VND' $null $adminToken
        if (@($rates.currentRates).Count -eq 0) {
            Invoke-Pa5 PUT 'admin/exchange-rates' @{
                baseCurrency = 'USD'; targetCurrency = 'VND'; rate = 24650; source = 'PA5 QA baseline'
            } $adminToken | Out-Null
        }
        @{
            backend = $Backend; adminEmail = $env:FINSYNC_QA_ADMIN_EMAIL
            owner = $owner; lockTarget = $target; group = $group.name; groupId = $groupId
            simplifiedTransfers = $plan
        } | ConvertTo-Json -Depth 8 | Set-Content -LiteralPath $CredentialFile
        [pscustomobject]@{ group = $group.name; expenses = $samples.Count; plan = $plan; lockTargetEmail = $target.email } |
            ConvertTo-Json -Depth 5
    } finally {
        Invoke-Pa5 POST 'auth/logout' $null $token | Out-Null
    }
} finally {
    Invoke-Pa5 POST 'auth/logout' $null $adminToken | Out-Null
}
