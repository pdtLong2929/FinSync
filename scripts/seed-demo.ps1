<#
.SYNOPSIS
    Idempotent live-demo data seeder for FinSync (PA5 15-minute Demo).
.DESCRIPTION
    Seeds realistic non-custodial demo data through the real Spring Boot REST API
    (no demo fixtures embedded into production backend code). Safe to re-run.
.EXAMPLE
    .\scripts\seed-demo.ps1
    .\scripts\seed-demo.ps1 -BaseUrl "http://localhost:8080/api/v1" -DemoPassword "Demo-Password-123"
    .\scripts\seed-demo.ps1 -PrimaryEmail "user@example.com" -PrimaryPassword $env:FINSYNC_SEED_PASSWORD
#>
[CmdletBinding()]
param(
    [string]$BaseUrl = "http://localhost:8080/api/v1",
    [string]$DemoPassword = "Demo-Password-123",
    [string]$PrimaryEmail = "alice.demo@finsync.local",
    [string]$PrimaryPassword = "",
    [string]$PrimaryDisplayName = "Alice Nguyen"
)

Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

# Deterministic V3 system category UUIDs
$CAT_FOOD          = "11111111-1111-4111-8111-111111111101"
$CAT_TRANSPORT     = "11111111-1111-4111-8111-111111111102"
$CAT_HOUSING       = "11111111-1111-4111-8111-111111111103"
$CAT_GROCERIES     = "11111111-1111-4111-8111-111111111104"
$CAT_ENTERTAINMENT = "11111111-1111-4111-8111-111111111105"
$CAT_SALARY        = "22222222-2222-4222-8222-222222222201"

function New-SeedUuid([int]$n) {
    return ("00000000-0000-4000-8000-{0:D12}" -f $n)
}

function Invoke-FinSyncApi {
    param(
        [string]$Method,
        [string]$Path,
        [object]$Body = $null,
        [string]$Token = $null
    )

    $uri = ($BaseUrl.TrimEnd('/')) + $Path
    $headers = @{ "Accept" = "application/json" }
    if ($Token) {
        $headers["Authorization"] = "Bearer $Token"
    }

    $params = @{
        Method      = $Method
        Uri         = $uri
        Headers     = $headers
        ContentType = "application/json; charset=utf-8"
    }
    if ($null -ne $Body) {
        $json = $Body | ConvertTo-Json -Depth 10 -Compress
        $params["Body"] = [System.Text.Encoding]::UTF8.GetBytes($json)
    }

    try {
        $res = Invoke-RestMethod @params
        return @{ Ok = $true; Status = 200; Body = $res }
    } catch {
        $requestError = $_
        $resp = $requestError.Exception.Response
        if ($null -eq $resp) {
            throw
        }
        $statusCode = [int]$resp.StatusCode
        $raw = ""
        if ($resp -is [System.Net.Http.HttpResponseMessage]) {
            try {
                $raw = $resp.Content.ReadAsStringAsync().GetAwaiter().GetResult()
            } catch {
                $raw = $requestError.ErrorDetails.Message
            }
        } else {
            $stream = $resp.GetResponseStream()
            if ($null -ne $stream) {
                $reader = New-Object System.IO.StreamReader($stream, [System.Text.Encoding]::UTF8)
                $raw = $reader.ReadToEnd()
                $reader.Dispose()
            }
        }
        $parsed = $null
        if ($raw) {
            try { $parsed = $raw | ConvertFrom-Json } catch { $parsed = $raw }
        }
        return @{ Ok = $false; Status = $statusCode; Body = $parsed }
    }
}

function Ensure-User {
    param([string]$Email, [string]$DisplayName, [string]$Password = $DemoPassword)

    $reg = Invoke-FinSyncApi -Method "POST" -Path "/auth/register" -Body @{
        email       = $Email
        password    = $Password
        displayName = $DisplayName
    }
    if (-not $reg.Ok -and $reg.Status -ne 409) {
        throw "Failed to register ${Email}: HTTP $($reg.Status) - $($reg.Body | ConvertTo-Json -Compress)"
    }

    $login = Invoke-FinSyncApi -Method "POST" -Path "/auth/login" -Body @{
        email       = $Email
        password    = $Password
        clientType  = "MOBILE"
        deviceLabel = "PA5-Demo-Seeder"
    }
    if (-not $login.Ok) {
        throw "Failed to login ${Email}: HTTP $($login.Status)"
    }
    $profile = Invoke-FinSyncApi -Method "GET" -Path "/users/me" -Token $login.Body.accessToken
    if (-not $profile.Ok) {
        throw "Failed to read profile for ${Email}: HTTP $($profile.Status)"
    }
    return @{
        Email = $Email
        Name  = $profile.Body.displayName
        Token = $login.Body.accessToken
    }
}

function Ensure-Wallet {
    param([string]$Token, [string]$Name, [string]$Type, [string]$Currency, [decimal]$OpeningBalance, [string]$ColorKey)

    $overview = Invoke-FinSyncApi -Method "GET" -Path "/wallets?includeArchived=true" -Token $Token
    if (-not $overview.Ok) { throw "Failed to list wallets: HTTP $($overview.Status)" }
    foreach ($w in $overview.Body.wallets) {
        if ($w.name -eq $Name -and $w.currencyCode -eq $Currency) {
            return $w.id
        }
    }
    $created = Invoke-FinSyncApi -Method "POST" -Path "/wallets" -Token $Token -Body @{
        name           = $Name
        type           = $Type
        currencyCode   = $Currency
        openingBalance = $OpeningBalance
        colorKey       = $ColorKey
    }
    if (-not $created.Ok) {
        throw "Failed to create wallet ${Name}: HTTP $($created.Status) - $($created.Body | ConvertTo-Json -Compress)"
    }
    return $created.Body.id
}

function Ensure-Transaction {
    param(
        [string]$Token,
        [int]$SeedIndex,
        [string]$WalletId,
        [string]$CategoryId,
        [string]$Type,
        [string]$Scope,
        [decimal]$Amount,
        [string]$Date,
        [string]$Title,
        [string]$Note,
        [string]$GroupExpenseId = $null
    )

    $payload = @{
        requestId       = (New-SeedUuid $SeedIndex)
        walletId        = $WalletId
        type            = $Type
        scope           = $Scope
        amount          = $Amount
        transactionDate = $Date
        title           = $Title
        note            = $Note
    }
    if ($Scope -eq "PERSONAL") {
        $payload["categoryId"] = $CategoryId
    } elseif ($GroupExpenseId) {
        $payload["groupExpenseId"] = $GroupExpenseId
    }

    $res = Invoke-FinSyncApi -Method "POST" -Path "/transactions" -Token $Token -Body $payload
    if (-not $res.Ok -and $res.Status -ne 409) {
        throw "Failed to seed transaction '${Title}': HTTP $($res.Status) - $($res.Body | ConvertTo-Json -Compress)"
    }
    return $res
}

function Ensure-Budget {
    param([string]$Token, [string]$CategoryId, [string]$Title, [string]$Currency, [string]$PeriodType, [string]$RefDate, [decimal]$Limit)

    $res = Invoke-FinSyncApi -Method "POST" -Path "/budgets" -Token $Token -Body @{
        categoryId    = $CategoryId
        title         = $Title
        currencyCode  = $Currency
        periodType    = $PeriodType
        referenceDate = $RefDate
        limitAmount   = $Limit
    }
    if (-not $res.Ok -and $res.Status -ne 409) {
        throw "Failed to create budget '${Title}': HTTP $($res.Status) - $($res.Body | ConvertTo-Json -Compress)"
    }
}

function Ensure-Goal {
    param([string]$Token, [string]$Name, [string]$Currency, [decimal]$Target, [string]$StartDate, [string]$TargetDate, [string]$Note)

    $list = Invoke-FinSyncApi -Method "GET" -Path "/savings-goals?includeArchived=true" -Token $Token
    if (-not $list.Ok) { throw "Failed to list savings goals: HTTP $($list.Status)" }
    foreach ($g in $list.Body) {
        if ($g.name -eq $Name) { return $g.id }
    }
    $created = Invoke-FinSyncApi -Method "POST" -Path "/savings-goals" -Token $Token -Body @{
        name         = $Name
        currencyCode = $Currency
        targetAmount = $Target
        startDate    = $StartDate
        targetDate   = $TargetDate
        note         = $Note
    }
    if (-not $created.Ok) {
        throw "Failed to create savings goal '${Name}': HTTP $($created.Status)"
    }
    return $created.Body.id
}

Write-Host "Checking FinSync API health at $BaseUrl ..." -ForegroundColor Cyan
$healthUri = ($BaseUrl -replace "/api/v1/?$", "") + "/actuator/health"
$health = Invoke-RestMethod -Method GET -Uri $healthUri
if ($health.status -ne "UP") {
    throw "Backend health status is '$($health.status)' (expected UP)"
}

Write-Host "1/6 Preparing primary user and demo peers ..." -ForegroundColor Cyan
$primaryPassword = if ([string]::IsNullOrWhiteSpace($PrimaryPassword)) { $DemoPassword } else { $PrimaryPassword }
$alice   = Ensure-User -Email $PrimaryEmail -DisplayName $PrimaryDisplayName -Password $primaryPassword
$bob     = Ensure-User -Email "bob.demo@finsync.local"     -DisplayName "Bob Tran"
$charlie = Ensure-User -Email "charlie.demo@finsync.local" -DisplayName "Charlie Le"

Write-Host "2/6 Creating Alice's personal wallets (VND & USD) ..." -ForegroundColor Cyan
$cashWalletId = Ensure-Wallet -Token $alice.Token -Name "Cash Wallet" -Type "CASH" -Currency "VND" -OpeningBalance 3000000  -ColorKey "emerald"
$bankWalletId = Ensure-Wallet -Token $alice.Token -Name "Vietcombank" -Type "BANK" -Currency "VND" -OpeningBalance 25000000 -ColorKey "blue"
$usdWalletId  = Ensure-Wallet -Token $alice.Token -Name "Travel USD"  -Type "CASH" -Currency "USD" -OpeningBalance 500.00   -ColorKey "violet"

Write-Host "3/6 Seeding 4 months of personal transactions for MoM & AI Advisor ..." -ForegroundColor Cyan
$today = (Get-Date).Date
$m0First = Get-Date -Year $today.Year -Month $today.Month -Day 1
$m1First = $m0First.AddMonths(-1)
$m2First = $m0First.AddMonths(-2)
$m3First = $m0First.AddMonths(-3)
$m4First = $m0First.AddMonths(-4)

$txSeeds = @(
    # 3 Baseline months (M-4, M-3, M-2)
    @{ Id = 1;  Wallet = $bankWalletId; Cat = $CAT_SALARY;        Type = "INCOME";  Amt = 15000000; Date = $m4First.AddDays(4).ToString("yyyy-MM-dd");  Title = "Monthly Salary (M-4)" },
    @{ Id = 2;  Wallet = $cashWalletId; Cat = $CAT_FOOD;          Type = "EXPENSE"; Amt = 2100000;  Date = $m4First.AddDays(10).ToString("yyyy-MM-dd"); Title = "Dining & Coffee (M-4)" },
    @{ Id = 3;  Wallet = $bankWalletId; Cat = $CAT_HOUSING;       Type = "EXPENSE"; Amt = 4500000;  Date = $m4First.AddDays(5).ToString("yyyy-MM-dd");  Title = "Apartment Rent (M-4)" },

    @{ Id = 4;  Wallet = $bankWalletId; Cat = $CAT_SALARY;        Type = "INCOME";  Amt = 15000000; Date = $m3First.AddDays(4).ToString("yyyy-MM-dd");  Title = "Monthly Salary (M-3)" },
    @{ Id = 5;  Wallet = $cashWalletId; Cat = $CAT_FOOD;          Type = "EXPENSE"; Amt = 2200000;  Date = $m3First.AddDays(12).ToString("yyyy-MM-dd"); Title = "Dining & Coffee (M-3)" },
    @{ Id = 6;  Wallet = $bankWalletId; Cat = $CAT_HOUSING;       Type = "EXPENSE"; Amt = 4500000;  Date = $m3First.AddDays(5).ToString("yyyy-MM-dd");  Title = "Apartment Rent (M-3)" },
    @{ Id = 7;  Wallet = $cashWalletId; Cat = $CAT_TRANSPORT;     Type = "EXPENSE"; Amt = 600000;   Date = $m3First.AddDays(18).ToString("yyyy-MM-dd"); Title = "Fuel & Ride-hailing (M-3)" },

    @{ Id = 8;  Wallet = $bankWalletId; Cat = $CAT_SALARY;        Type = "INCOME";  Amt = 15000000; Date = $m2First.AddDays(4).ToString("yyyy-MM-dd");  Title = "Monthly Salary (M-2)" },
    @{ Id = 9;  Wallet = $cashWalletId; Cat = $CAT_FOOD;          Type = "EXPENSE"; Amt = 2300000;  Date = $m2First.AddDays(14).ToString("yyyy-MM-dd"); Title = "Dining & Coffee (M-2)" },
    @{ Id = 10; Wallet = $bankWalletId; Cat = $CAT_HOUSING;       Type = "EXPENSE"; Amt = 4500000;  Date = $m2First.AddDays(5).ToString("yyyy-MM-dd");  Title = "Apartment Rent (M-2)" },
    @{ Id = 11; Wallet = $cashWalletId; Cat = $CAT_GROCERIES;     Type = "EXPENSE"; Amt = 1200000;  Date = $m2First.AddDays(20).ToString("yyyy-MM-dd"); Title = "Supermarket Run (M-2)" },

    # Analyzed month (M-1): Food & Dining spikes >70% vs baseline (3,800,000 vs ~2,200,000) & exceeds 3,000,000 budget
    @{ Id = 12; Wallet = $bankWalletId; Cat = $CAT_SALARY;        Type = "INCOME";  Amt = 16000000; Date = $m1First.AddDays(4).ToString("yyyy-MM-dd");  Title = "Monthly Salary (M-1)" },
    @{ Id = 13; Wallet = $cashWalletId; Cat = $CAT_FOOD;          Type = "EXPENSE"; Amt = 3800000;  Date = $m1First.AddDays(15).ToString("yyyy-MM-dd"); Title = "Dining Spike & Team Lunch (M-1)" },
    @{ Id = 14; Wallet = $bankWalletId; Cat = $CAT_HOUSING;       Type = "EXPENSE"; Amt = 4500000;  Date = $m1First.AddDays(5).ToString("yyyy-MM-dd");  Title = "Apartment Rent (M-1)" },
    @{ Id = 15; Wallet = $cashWalletId; Cat = $CAT_TRANSPORT;     Type = "EXPENSE"; Amt = 850000;   Date = $m1First.AddDays(19).ToString("yyyy-MM-dd"); Title = "Commute & Grab (M-1)" },
    @{ Id = 16; Wallet = $cashWalletId; Cat = $CAT_ENTERTAINMENT; Type = "EXPENSE"; Amt = 950000;   Date = $m1First.AddDays(22).ToString("yyyy-MM-dd"); Title = "Cinema & Weekend Hangout (M-1)" },

    # Current month (M0): Food & Dining at 2,250,000 / 3,000,000 (75% -> ready to trigger 80%/100% alerts live)
    @{ Id = 17; Wallet = $bankWalletId; Cat = $CAT_SALARY;        Type = "INCOME";  Amt = 16000000; Date = $m0First.ToString("yyyy-MM-dd");             Title = "Monthly Salary (Current)" },
    @{ Id = 18; Wallet = $cashWalletId; Cat = $CAT_FOOD;          Type = "EXPENSE"; Amt = 2250000;  Date = $m0First.ToString("yyyy-MM-dd");             Title = "Current Month Dining Baseline" },
    @{ Id = 19; Wallet = $usdWalletId;  Cat = $CAT_TRANSPORT;     Type = "EXPENSE"; Amt = 25.50;    Date = $m0First.ToString("yyyy-MM-dd");             Title = "Airport Shuttle (USD)" }
)

foreach ($txItem in $txSeeds) {
    Ensure-Transaction -Token $alice.Token -SeedIndex $txItem.Id -WalletId $txItem.Wallet `
        -CategoryId $txItem.Cat -Type $txItem.Type -Scope "PERSONAL" `
        -Amount $txItem.Amt -Date $txItem.Date -Title $txItem.Title -Note "Seeded PA5 demo fixture" | Out-Null
}

Write-Host "4/6 Creating budgets (M-1 exceeded + M0 at 75% ready for 80%/100% live alert) ..." -ForegroundColor Cyan
Ensure-Budget -Token $alice.Token -CategoryId $CAT_FOOD -Title "Food & Dining ($($m1First.ToString('yyyy-MM')))" `
    -Currency "VND" -PeriodType "MONTHLY" -RefDate $m1First.ToString("yyyy-MM-dd") -Limit 3000000
Ensure-Budget -Token $alice.Token -CategoryId $CAT_FOOD -Title "Food & Dining ($($m0First.ToString('yyyy-MM')))" `
    -Currency "VND" -PeriodType "MONTHLY" -RefDate $m0First.ToString("yyyy-MM-dd") -Limit 3000000

Write-Host "5/6 Creating Savings Goal & initial ALLOCATE reserve ..." -ForegroundColor Cyan
$goalId = Ensure-Goal -Token $alice.Token -Name "MacBook Pro Fund" -Currency "VND" -Target 20000000 `
    -StartDate $m1First.ToString("yyyy-MM-dd") -TargetDate $m0First.AddMonths(6).ToString("yyyy-MM-dd") `
    -Note "Demo savings reserve on Vietcombank"
$allocRes = Invoke-FinSyncApi -Method "POST" -Path "/savings-goals/$goalId/contributions" -Token $alice.Token -Body @{
    requestId = (New-SeedUuid 30)
    walletId  = $bankWalletId
    type      = "ALLOCATE"
    amount    = 6000000
    entryDate = $m0First.ToString("yyyy-MM-dd")
    note      = "Initial demo savings allocation"
}
if (-not $allocRes.Ok -and $allocRes.Status -ne 409) {
    throw "Failed to seed savings allocation: HTTP $($allocRes.Status)"
}

Write-Host "6/6 Seeding Group 'Da Lat Trip' with shared fund & cyclic 3-way debt ..." -ForegroundColor Cyan
$groupsRes = Invoke-FinSyncApi -Method "GET" -Path "/groups" -Token $alice.Token
if (-not $groupsRes.Ok) { throw "Failed to list groups: HTTP $($groupsRes.Status)" }
$existingGroup = $groupsRes.Body | Where-Object { $_.name -eq "Da Lat Trip" } | Select-Object -First 1

if ($null -eq $existingGroup) {
    $grp = Invoke-FinSyncApi -Method "POST" -Path "/groups" -Token $alice.Token -Body @{
        name         = "Da Lat Trip"
        description  = "PA5 Demo Group - shared fund + cyclic debt simplification"
        currencyCode = "VND"
        fundName     = "Quy chung Da Lat"
    }
    if (-not $grp.Ok) { throw "Failed to create group: HTTP $($grp.Status)" }
    $groupId = $grp.Body.id

    # Invite Bob & Charlie using a multi-use invitation token
    $inv = Invoke-FinSyncApi -Method "POST" -Path "/groups/$groupId/invitations" -Token $alice.Token -Body @{
        maxUses        = 5
        expiresInHours = 48
    }
    if (-not $inv.Ok) { throw "Failed to create invitation: HTTP $($inv.Status)" }
    $inviteToken = $inv.Body.token

    $bobJoin = Invoke-FinSyncApi -Method "POST" -Path "/groups/invitations/accept" -Token $bob.Token -Body @{ token = $inviteToken }
    if (-not $bobJoin.Ok) { throw "Bob failed to accept invitation: HTTP $($bobJoin.Status)" }
    $charlieJoin = Invoke-FinSyncApi -Method "POST" -Path "/groups/invitations/accept" -Token $charlie.Token -Body @{ token = $inviteToken }
    if (-not $charlieJoin.Ok) { throw "Charlie failed to accept invitation: HTTP $($charlieJoin.Status)" }

    $groupDetail = (Invoke-FinSyncApi -Method "GET" -Path "/groups/$groupId" -Token $alice.Token).Body
    $aliceMemberId   = ($groupDetail.members | Where-Object { $_.displayName -eq $alice.Name }).id
    $bobMemberId     = ($groupDetail.members | Where-Object { $_.displayName -eq "Bob Tran" }).id
    $charlieMemberId = ($groupDetail.members | Where-Object { $_.displayName -eq "Charlie Le" }).id
    $allSplits = @(
        @{ memberId = $aliceMemberId },
        @{ memberId = $bobMemberId },
        @{ memberId = $charlieMemberId }
    )

    # Shared fund contributions
    Invoke-FinSyncApi -Method "POST" -Path "/groups/$groupId/fund/entries" -Token $alice.Token -Body @{
        requestId = (New-SeedUuid 40); type = "CONTRIBUTION"; memberId = $aliceMemberId
        amount = 1500000; entryDate = $m0First.ToString("yyyy-MM-dd"); note = "Alice fund deposit"
    } | Out-Null
    Invoke-FinSyncApi -Method "POST" -Path "/groups/$groupId/fund/entries" -Token $alice.Token -Body @{
        requestId = (New-SeedUuid 41); type = "CONTRIBUTION"; memberId = $bobMemberId
        amount = 1500000; entryDate = $m0First.ToString("yyyy-MM-dd"); note = "Bob fund deposit"
    } | Out-Null

    # Cyclic 3-way EXPENSES + 1 GROUP_FUND expense
    $exp1 = Invoke-FinSyncApi -Method "POST" -Path "/groups/$groupId/expenses" -Token $alice.Token -Body @{
        requestId = (New-SeedUuid 42); categoryId = $CAT_HOUSING; paidByMemberId = $aliceMemberId
        title = "Homestay Booking"; note = "Split equally"; amount = 900000
        expenseDate = $m0First.ToString("yyyy-MM-dd"); fundingSource = "MEMBERS"; splitMode = "EQUAL"; splits = $allSplits
    }
    Invoke-FinSyncApi -Method "POST" -Path "/groups/$groupId/expenses" -Token $bob.Token -Body @{
        requestId = (New-SeedUuid 43); categoryId = $CAT_FOOD; paidByMemberId = $bobMemberId
        title = "BBQ Dinner"; note = "Split equally"; amount = 600000
        expenseDate = $m0First.ToString("yyyy-MM-dd"); fundingSource = "MEMBERS"; splitMode = "EQUAL"; splits = $allSplits
    } | Out-Null
    Invoke-FinSyncApi -Method "POST" -Path "/groups/$groupId/expenses" -Token $charlie.Token -Body @{
        requestId = (New-SeedUuid 44); categoryId = $CAT_TRANSPORT; paidByMemberId = $charlieMemberId
        title = "Motorbike Rental"; note = "Split equally"; amount = 300000
        expenseDate = $m0First.ToString("yyyy-MM-dd"); fundingSource = "MEMBERS"; splitMode = "EQUAL"; splits = $allSplits
    } | Out-Null
    Invoke-FinSyncApi -Method "POST" -Path "/groups/$groupId/expenses" -Token $alice.Token -Body @{
        requestId = (New-SeedUuid 45); categoryId = $CAT_ENTERTAINMENT; paidByMemberId = $null
        title = "Cable Car Tickets (Shared Fund)"; note = "Paid from group fund"; amount = 600000
        expenseDate = $m0First.ToString("yyyy-MM-dd"); fundingSource = "GROUP_FUND"; splitMode = "EQUAL"; splits = $allSplits
    } | Out-Null

    if ($exp1.Ok) {
        Ensure-Transaction -Token $alice.Token -SeedIndex 46 -WalletId $bankWalletId -CategoryId $null `
            -Type "EXPENSE" -Scope "GROUP_MOVEMENT" -Amount 900000 -Date $m0First.ToString("yyyy-MM-dd") `
            -Title "Homestay Out-of-Pocket Link" -Note "Linked GROUP_MOVEMENT (non-double-counted)" `
            -GroupExpenseId $exp1.Body.id | Out-Null
    }
}

Write-Host "`n=== FinSync PA5 Demo Seed Complete ===" -ForegroundColor Green
Write-Host "Primary User: $($alice.Email)"
Write-Host "Demo peer users (password: $DemoPassword):"
Write-Host "  - Peer User 1  : bob.demo@finsync.local"
Write-Host "  - Peer User 2  : charlie.demo@finsync.local"
Write-Host "Ready Demo Cues:"
Write-Host "  1. Personal/Budget (Nhat): Food & Dining current month is at 75% (2.25M / 3M) -> add 200k then 600k to show 80%/100% alerts."
Write-Host "  2. Group/Debt (Dat)      : 'Da Lat Trip' has shared fund (2.4M balance) + simplified net debts (Charlie owes Alice 300k)."
Write-Host "  3. AI Advisor (Hoa)      : Call POST /api/v1/ai/analyses for month '$($m0First.ToString('yyyy-MM'))' (analyzes $($m1First.ToString('yyyy-MM')) spike)."
Write-Host "  4. Admin Web (Dat)       : Set FINSYNC_BOOTSTRAP_ADMIN_EMAIL & FINSYNC_BOOTSTRAP_ADMIN_PASSWORD in .env before starting Docker."
