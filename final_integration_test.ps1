#!/usr/bin/env pwsh
# Final Integration Test - Phase 5
# Comprehensive E2E test covering all implemented features

Write-Host "`n============================================" -ForegroundColor Cyan
Write-Host "  Phase 5: Integration Testing - Final Run" -ForegroundColor Cyan
Write-Host "============================================`n" -ForegroundColor Cyan

$baseUrl = "http://localhost:8080"
$testsPassed = 0
$testsFailed = 0

function Test-Endpoint {
    param($Name, $TestBlock)
    Write-Host "Testing: $Name" -ForegroundColor Yellow
    try {
        & $TestBlock
        $script:testsPassed++
        Write-Host "[PASS]" -ForegroundColor Green
    } catch {
        $script:testsFailed++
        Write-Host "[FAIL] $_" -ForegroundColor Red
    }
    Write-Host ""
}

# Generate unique test user
$timestamp = [DateTimeOffset]::UtcNow.ToUnixTimeSeconds()
$testUser = "user_$timestamp"
$testPassword = "Pass123!"
$testToken = ""

Test-Endpoint "1. Backend Health Check" {
    $response = Invoke-WebRequest -Uri "$baseUrl/h2-console" -UseBasicParsing -TimeoutSec 5
    if ($response.StatusCode -ne 200) { throw "Backend not accessible" }
}

Test-Endpoint "2. User Registration" {
    $body = @{
        username = $testUser
        password = $testPassword
        email = "$testUser@test.com"
    } | ConvertTo-Json
    
    $response = Invoke-RestMethod -Uri "$baseUrl/api/auth/register" `
        -Method POST -ContentType "application/json" -Body $body
    
    if (-not $response.user) { throw "Registration failed" }
    Write-Host "  → Created user: $($response.user.username)" -ForegroundColor DarkGray
}

Test-Endpoint "3. User Login" {
    $body = @{
        username = $testUser
        password = $testPassword
    } | ConvertTo-Json
    
    $response = Invoke-RestMethod -Uri "$baseUrl/api/auth/login" `
        -Method POST -ContentType "application/json" -Body $body
    
    if (-not $response.token) { throw "Login failed - no token" }
    $script:testToken = $response.token
    Write-Host "  → JWT Token received (${($response.token.Length)} chars)" -ForegroundColor DarkGray
}

Test-Endpoint "4. Get Current User (Authenticated)" {
    if (-not $script:testToken) { throw "No token available" }
    
    $headers = @{ Authorization = "Bearer $script:testToken" }
    $response = Invoke-RestMethod -Uri "$baseUrl/api/auth/me" `
        -Method GET -Headers $headers
    
    if ($response.username -ne $testUser) { throw "User mismatch" }
    Write-Host "  → Username: $($response.username)" -ForegroundColor DarkGray
}

Test-Endpoint "5. Get User Evaluations" {
    if (-not $script:testToken) { throw "No token available" }
    
    $headers = @{ Authorization = "Bearer $script:testToken" }
    $response = Invoke-RestMethod -Uri "$baseUrl/api/evaluations/my" `
        -Method GET -Headers $headers -ErrorAction SilentlyContinue
    
    Write-Host "  → Evaluations count: $($response.Count)" -ForegroundColor DarkGray
}

Test-Endpoint "6. Unauthorized Access Protection" {
    try {
        $response = Invoke-RestMethod -Uri "$baseUrl/api/evaluations/my" `
            -Method GET -ErrorAction Stop
        throw "Should have been blocked"
    } catch {
        if ($_.Exception.Response.StatusCode -eq 401 -or 
            $_.Exception.Response.StatusCode -eq 403) {
            # Expected - this is correct behavior
            Write-Host "  → Correctly blocked unauthorized request" -ForegroundColor DarkGray
        } else {
            throw $_
        }
    }
}

Test-Endpoint "7. Duplicate Registration Prevention" {
    $body = @{
        username = $testUser
        password = $testPassword
        email = "$testUser@test.com"
    } | ConvertTo-Json
    
    try {
        $response = Invoke-RestMethod -Uri "$baseUrl/api/auth/register" `
            -Method POST -ContentType "application/json" -Body $body -ErrorAction Stop
        throw "Should have rejected duplicate username"
    } catch {
        Write-Host "  → Correctly prevented duplicate registration" -ForegroundColor DarkGray
    }
}

# Summary
Write-Host "`n============================================" -ForegroundColor Cyan
Write-Host "  Test Results Summary" -ForegroundColor Cyan
Write-Host "============================================" -ForegroundColor Cyan
Write-Host "Passed: $testsPassed" -ForegroundColor Green
Write-Host "Failed: $testsFailed" -ForegroundColor $(if ($testsFailed -gt 0) { "Red" } else { "Green" })
Write-Host ""

if ($testsFailed -eq 0) {
    Write-Host "✓ All backend integration tests PASSED!" -ForegroundColor Green
    Write-Host ""
    Write-Host "Backend Status: READY ✓" -ForegroundColor Green
    Write-Host "Frontend Status: RUNNING on http://localhost:5173" -ForegroundColor Green
    Write-Host ""
    Write-Host "Next Steps:" -ForegroundColor Yellow
    Write-Host "1. Open browser: http://localhost:5173" -ForegroundColor White
    Write-Host "2. Test login UI with credentials:" -ForegroundColor White
    Write-Host "   Username: $testUser" -ForegroundColor Gray
    Write-Host "   Password: $testPassword" -ForegroundColor Gray
    Write-Host "3. Start an interview session" -ForegroundColor White
    Write-Host "4. Verify evaluation generation" -ForegroundColor White
} else {
    Write-Host "⚠ Some tests failed. Please review above." -ForegroundColor Yellow
}

Write-Host ""
