$ErrorActionPreference = "Stop"
$base = "http://127.0.0.1:8080/api"

function PostJson($url, $body, $token) {
    $h = @{}
    if ($token) { $h.Authorization = "Bearer $token" }
    Invoke-RestMethod -Uri $url -Method Post -Body ($body | ConvertTo-Json) -ContentType "application/json" -Headers $h
}
function GetJson($url, $token) {
    $h = @{}
    if ($token) { $h.Authorization = "Bearer $token" }
    Invoke-RestMethod -Uri $url -Method Get -Headers $h
}
function Get-Otp($email) {
    $box = Invoke-RestMethod "http://127.0.0.1:8025/api/v1/messages"
    $msg = $box.messages | Where-Object { (($_ | ConvertTo-Json -Depth 6) -match [regex]::Escape($email)) } | Select-Object -First 1
    if (-not $msg) { throw "no mail for $email" }
    $full = Invoke-RestMethod "http://127.0.0.1:8025/api/v1/message/$($msg.ID)"
    $txt = "$($full.Text) $($full.HTML)"
    if ($txt -match "(?<!\d)(\d{6})(?!\d)") { return $Matches[1] }
    throw "no otp found in mail for $email"
}

Write-Host "== 1. register provider + receiver =="
PostJson "$base/auth/register" @{ name="Prakash Kumar"; email="prov@test.com"; password="Passw0rd1"; role="PROVIDER"; category="ELECTRICIAN"; latitude=12.9716; longitude=77.5946; address="MG Road, Bengaluru" } | Out-Null
PostJson "$base/auth/register" @{ name="Ritu Sharma"; email="recv@test.com"; password="Passw0rd1"; role="RECEIVER"; latitude=12.9750; longitude=77.6000; address="Indiranagar, Bengaluru" } | Out-Null

Write-Host "== 2. OTP verify (from Mailpit) =="
$otpP = Get-Otp "prov@test.com"; Write-Host "provider otp=$otpP"
$vP = PostJson "$base/auth/verify-otp" @{ email="prov@test.com"; otp=$otpP; purpose="REGISTER" }
$otpR = Get-Otp "recv@test.com"; Write-Host "receiver otp=$otpR"
$vR = PostJson "$base/auth/verify-otp" @{ email="recv@test.com"; otp=$otpR; purpose="REGISTER" }

Write-Host "== 3. login both =="
$p = PostJson "$base/auth/login" @{ email="prov@test.com"; password="Passw0rd1" }
$r = PostJson "$base/auth/login" @{ email="recv@test.com"; password="Passw0rd1" }
$pt = $p.token; $rt = $r.token
Write-Host "provider role=$($p.user.role) receiver role=$($r.user.role)"

Write-Host "== 4. provider creates listing =="
$l = PostJson "$base/provider/listings" @{ category="ELECTRICIAN"; title="Fan & switch repair"; description="Same-day repairs"; price=300; priceUnit="PER_HOUR" } $pt
$listingId = $l.id
Write-Host "listing id=$listingId active=$($l.active)"

Write-Host "== 5. receiver searches =="
$s = GetJson "$base/receiver/search?category=ELECTRICIAN&lat=12.9750&lng=77.6000&radiusKm=3" $rt
Write-Host "results=$($s.items.Count) firstTitle=$($s.items[0].title) distanceKm=$($s.items[0].distanceKm)"

Write-Host "== 6. booking create -> accept -> complete =="
$b = PostJson "$base/receiver/bookings" @{ listingId=$listingId; latitude=12.9750; longitude=77.6000; address="12 Indiranagar 100ft Rd"; description="Ceiling fan sparking" } $rt
$bid = $b.id
Write-Host "booking id=$bid status=$($b.status)"
PostJson "$base/provider/bookings/$bid/accept" @{} $pt | Out-Null
PostJson "$base/provider/bookings/$bid/complete" @{} $pt | Out-Null
Write-Host "accepted + completed"

Write-Host "== 7. rating =="
$rate = PostJson "$base/receiver/bookings/$bid/rating" @{ stars=5; comment="Fast and clean work" } $rt
Write-Host "rating saved stars=$($rate.stars) providerAvg=$($rate.providerRatingAvg)"

Write-Host "== 8. chatbot allowed + refused =="
$c1 = PostJson "$base/chat" @{ message="How do I book an electrician near me?" } $rt
Write-Host "bot(allowed): $($c1.reply.Substring(0,[Math]::Min(90,$c1.reply.Length)))"
$c2 = PostJson "$base/chat" @{ message="What is the weather today?" } $rt
Write-Host "bot(refused=$($c2.domainRefused)): $($c2.reply.Substring(0,[Math]::Min(70,$c2.reply.Length)))"

Write-Host "== 9. report + admin flow =="
PostJson "$base/reports" @{ targetUserId=$r.user.id; reason="Test report for admin queue" } $pt | Out-Null
$a = PostJson "$base/auth/login" @{ email="admin@smartlocal.app"; password="change-me-admin-password" }
$at = $a.token
$sum = GetJson "$base/admin/analytics/summary" $at
Write-Host "admin summary: users=$($sum.totalUsers) providers=$($sum.totalProviders) receivers=$($sum.totalReceivers) bookings=$($sum.totalBookings) completed=$($sum.completedBookings) openReports=$($sum.openReports)"
$reports = GetJson "$base/admin/reports?status=OPEN" $at
$rid = $reports.items[0].id
PostJson "$base/admin/reports/$rid/resolve" @{ outcome="NO_ACTION"; note="Checked - not a violation" } $at | Out-Null
Write-Host "report resolved"
$users = GetJson "$base/admin/users?role=PROVIDER" $at
$pid = $users.items[0].id
PostJson "$base/admin/users/$pid/dismiss" @{ action="SUSPEND" } $at | Out-Null
try { PostJson "$base/auth/login" @{ email="prov@test.com"; password="Passw0rd1" } | Out-Null; Write-Host "WARN: suspended login still worked!" } catch { Write-Host "suspended login blocked OK" }
PostJson "$base/admin/users/$pid/reinstate" @{} $at | Out-Null
Write-Host "reinstated"

Write-Host "== ALL SMOKE TESTS PASSED =="
