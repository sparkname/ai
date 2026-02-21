# AI Mock Interview - Phase 5 Integration Test Script
# 集成测试脚本

Write-Host "===== AI Mock Interview Integration Tests =====" -ForegroundColor Cyan
Write-Host ""

$baseUrl = "http://localhost:8080"
$testUsername = "testuser_$(Get-Random)"
$testPassword = "Test123456"
$testEmail = "test@example.com"

# Test 1: 数据库验证
Write-Host "[Test 1] Database Verification - 检查 H2 控制台" -ForegroundColor Yellow
try {
    $response = Invoke-WebRequest -Uri "$baseUrl/h2-console" -Method GET -UseBasicParsing
    if ($response.StatusCode -eq 200) {
        Write-Host "✓ H2 Console is accessible" -ForegroundColor Green
    }
} catch {
    Write-Host "✗ H2 Console failed: $_" -ForegroundColor Red
}
Write-Host ""

# Test 2: 用户注册
Write-Host "[Test 2] User Registration - 用户注册" -ForegroundColor Yellow
try {
    $registerBody = @{
        username = $testUsername
        password = $testPassword
        email = $testEmail
    } | ConvertTo-Json

    $response = Invoke-RestMethod -Uri "$baseUrl/api/auth/register" `
        -Method POST `
        -ContentType "application/json" `
        -Body $registerBody

    Write-Host "✓ User registered successfully: $($response.username)" -ForegroundColor Green
    Write-Host "  User ID: $($response.id)" -ForegroundColor Gray
} catch {
    $errorDetail = $_.ErrorDetails.Message
    Write-Host "✗ Registration failed: $errorDetail" -ForegroundColor Red
}
Write-Host ""

# Test 3: 用户登录
Write-Host "[Test 3] User Login - 用户登录" -ForegroundColor Yellow
$token = $null
try {
    $loginBody = @{
        username = $testUsername
        password = $testPassword
    } | ConvertTo-Json

    $response = Invoke-RestMethod -Uri "$baseUrl/api/auth/login" `
        -Method POST `
        -ContentType "application/json" `
        -Body $loginBody

    $token = $response.token
    Write-Host "✓ Login successful" -ForegroundColor Green
    Write-Host "  Token: $($token.Substring(0, 20))..." -ForegroundColor Gray
} catch {
    $errorDetail = $_.ErrorDetails.Message
    Write-Host "✗ Login failed: $errorDetail" -ForegroundColor Red
}
Write-Host ""

# Test 4: 获取当前用户信息（需要认证）
Write-Host "[Test 4] Get Current User - 获取当前用户信息" -ForegroundColor Yellow
if ($token) {
    try {
        $headers = @{
            Authorization = "Bearer $token"
        }

        $response = Invoke-RestMethod -Uri "$baseUrl/api/auth/me" `
            -Method GET `
            -Headers $headers

        Write-Host "✓ User info retrieved successfully" -ForegroundColor Green
        Write-Host "  Username: $($response.username)" -ForegroundColor Gray
        Write-Host "  Email: $($response.email)" -ForegroundColor Gray
    } catch {
        $errorDetail = $_.ErrorDetails.Message
        Write-Host "✗ Get user info failed: $errorDetail" -ForegroundColor Red
    }
} else {
    Write-Host "⊗ Skipped - No token available" -ForegroundColor DarkGray
}
Write-Host ""

# Test 5: WebSocket 连接测试（基础验证）
Write-Host "[Test 5] WebSocket Connection - WebSocket 连接验证" -ForegroundColor Yellow
Write-Host "  WebSocket endpoint: ws://localhost:8080/ws/interview" -ForegroundColor Gray
Write-Host "  Note: Full WebSocket test requires frontend integration" -ForegroundColor DarkGray
Write-Host ""

# Test 6: 未授权访问测试
Write-Host "[Test 6] Unauthorized Access - 未授权访问测试" -ForegroundColor Yellow
try {
    $response = Invoke-RestMethod -Uri "$baseUrl/api/evaluations/my" `
        -Method GET `
        -ErrorAction Stop
    Write-Host "✗ Should have returned 401/403 but got: $($response.StatusCode)" -ForegroundColor Red
} catch {
    if ($_.Exception.Response.StatusCode -eq 401 -or $_.Exception.Response.StatusCode -eq 403) {
        Write-Host "✓ Correctly blocked unauthorized access" -ForegroundColor Green
    } else {
        Write-Host "? Unexpected error: $($_.Exception.Response.StatusCode)" -ForegroundColor Yellow
    }
}
Write-Host ""

# Test 7: 评估端点测试（有认证）
Write-Host "[Test 7] Evaluation Endpoint - 评估端点测试" -ForegroundColor Yellow
if ($token) {
    try {
        $headers = @{
            Authorization = "Bearer $token"
        }

        $response = Invoke-RestMethod -Uri "$baseUrl/api/evaluations/my" `
            -Method GET `
            -Headers $headers

        Write-Host "✓ Evaluations endpoint is accessible" -ForegroundColor Green
        Write-Host "  Total evaluations: $($response.Count)" -ForegroundColor Gray
    } catch {
        if ($_.Exception.Response.StatusCode -eq 200) {
            Write-Host "✓ Evaluations endpoint is accessible (empty list)" -ForegroundColor Green
        } else {
            Write-Host "? Endpoint issue: $($_.Exception.Message)" -ForegroundColor Yellow
        }
    }
} else {
    Write-Host "⊗ Skipped - No token available" -ForegroundColor DarkGray
}
Write-Host ""

# Summary
Write-Host "===== Test Summary =====" -ForegroundColor Cyan
Write-Host "Backend is running on: $baseUrl" -ForegroundColor White
Write-Host "H2 Console: $baseUrl/h2-console" -ForegroundColor White
Write-Host ""
Write-Host "Next Steps:" -ForegroundColor Cyan
Write-Host "1. Test frontend login/register UI" -ForegroundColor White
Write-Host "2. Start an interview session with WebSocket" -ForegroundColor White
Write-Host "3. Complete interview and verify evaluation generation" -ForegroundColor White
Write-Host "4. Check interview history and evaluation display" -ForegroundColor White
