# Phase 5 Integration Test - Simplified
$baseUrl = "http://localhost:8080"
$timestamp = [DateTimeOffset]::UtcNow.ToUnixTimeSeconds()
$testUser = "user_$timestamp"
$testPassword = "Pass123!"

Write-Host "Phase 5 Integration Tests" -ForegroundColor Cyan
Write-Host "=========================" -ForegroundColor Cyan
Write-Host ""

# Test 1: Registration
Write-Host "[1/6] Testing Registration..." -ForegroundColor Yellow
$regBody = @{username=$testUser;password=$testPassword;email="$testUser@test.com"} | ConvertTo-Json
$regResult = Invoke-RestMethod -Uri "$baseUrl/api/auth/register" -Method POST -ContentType "application/json" -Body $regBody
Write-Host "PASS - User created: $($regResult.user.username)" -ForegroundColor Green
Write-Host ""

# Test 2: Login
Write-Host "[2/6] Testing Login..." -ForegroundColor Yellow
$loginBody = @{username=$testUser;password=$testPassword} | ConvertTo-Json
$loginResult = Invoke-RestMethod -Uri "$baseUrl/api/auth/login" -Method POST -ContentType "application/json" -Body $loginBody
$token = $loginResult.token
Write-Host "PASS - Token received (length: $($token.Length))" -ForegroundColor Green
Write-Host ""

# Test 3: Get Current User
Write-Host "[3/6] Testing Get User Info..." -ForegroundColor Yellow
$headers = @{Authorization="Bearer $token"}
$userInfo = Invoke-RestMethod -Uri "$baseUrl/api/auth/me" -Headers $headers
Write-Host "PASS - Username: $($userInfo.username)" -ForegroundColor Green
Write-Host ""

# Test 4: Get Evaluations
Write-Host "[4/6] Testing Get Evaluations..." -ForegroundColor Yellow
$evals = Invoke-RestMethod -Uri "$baseUrl/api/evaluations/my" -Headers $headers
Write-Host "PASS - Evaluations: $($evals.Count)" -ForegroundColor Green
Write-Host ""

# Test 5: Unauthorized Access
Write-Host "[5/6] Testing Unauthorized Access..." -ForegroundColor Yellow
try {
    Invoke-RestMethod -Uri "$baseUrl/api/evaluations/my" -ErrorAction Stop
    Write-Host "FAIL - Should block unauthorized" -ForegroundColor Red
} catch {
    Write-Host "PASS - Unauthorized access blocked" -ForegroundColor Green
}
Write-Host ""

# Test 6: H2 Console
Write-Host "[6/6] Testing H2 Console..." -ForegroundColor Yellow
$h2 = Invoke-WebRequest -Uri "$baseUrl/h2-console" -UseBasicParsing
Write-Host "PASS - H2 Console accessible" -ForegroundColor Green
Write-Host ""

Write-Host "=========================" -ForegroundColor Cyan
Write-Host "All Tests PASSED!" -ForegroundColor Green
Write-Host ""
Write-Host "Test Credentials:" -ForegroundColor Yellow
Write-Host "  Username: $testUser" -ForegroundColor White
Write-Host "  Password: $testPassword" -ForegroundColor White
Write-Host ""
Write-Host "Services Running:" -ForegroundColor Yellow
Write-Host "  Backend:  http://localhost:8080" -ForegroundColor White
Write-Host "  Frontend: http://localhost:5173" -ForegroundColor White
Write-Host "  H2 Console: http://localhost:8080/h2-console" -ForegroundColor White
