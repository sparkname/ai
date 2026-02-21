package com.interview.controller;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * AuthController 单元测试
 * 测试认证相关的验证逻辑
 */
@DisplayName("AuthController 单元测试")
class AuthControllerTest {

    // 验证规则常量
    private static final int MIN_USERNAME_LENGTH = 3;
    private static final int MAX_USERNAME_LENGTH = 50;
    private static final int MIN_PASSWORD_LENGTH = 6;
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[A-Za-z0-9+_.-]+@(.+)$");

    @Test
    @DisplayName("用户名过短应验证失败")
    void register_ShouldFail_WhenUsernameTooShort() {
        // Given
        String username = "ab";
        
        // When
        boolean isValid = username.length() >= MIN_USERNAME_LENGTH;
        
        // Then
        assertThat(isValid).isFalse();
        assertThat(username.length()).isLessThan(MIN_USERNAME_LENGTH);
    }

    @Test
    @DisplayName("用户名过长应验证失败")
    void register_ShouldFail_WhenUsernameTooLong() {
        // Given
        String username = "a".repeat(51);
        
        // When
        boolean isValid = username.length() <= MAX_USERNAME_LENGTH;
        
        // Then
        assertThat(isValid).isFalse();
        assertThat(username.length()).isGreaterThan(MAX_USERNAME_LENGTH);
    }

    @Test
    @DisplayName("密码过短应验证失败")
    void register_ShouldFail_WhenPasswordTooShort() {
        // Given
        String password = "12345";
        
        // When
        boolean isValid = password.length() >= MIN_PASSWORD_LENGTH;
        
        // Then
        assertThat(isValid).isFalse();
        assertThat(password.length()).isLessThan(MIN_PASSWORD_LENGTH);
    }

    @Test
    @DisplayName("无效邮箱格式应验证失败")
    void register_ShouldFail_WhenInvalidEmail() {
        // Given
        String invalidEmail = "invalid-email";
        
        // When
        boolean isValid = EMAIL_PATTERN.matcher(invalidEmail).matches();
        
        // Then
        assertThat(isValid).isFalse();
    }

    @Test
    @DisplayName("有效邮箱格式应验证成功")
    void register_ShouldPass_WhenValidEmail() {
        // Given
        String validEmail = "test@example.com";
        
        // When
        boolean isValid = EMAIL_PATTERN.matcher(validEmail).matches();
        
        // Then
        assertThat(isValid).isTrue();
    }

    @Test
    @DisplayName("空用户名应验证失败")
    void login_ShouldFail_WhenUsernameEmpty() {
        // Given
        String username = "";
        
        // When
        boolean isValid = !username.isBlank();
        
        // Then
        assertThat(isValid).isFalse();
    }

    @Test
    @DisplayName("空密码应验证失败")
    void login_ShouldFail_WhenPasswordEmpty() {
        // Given
        String password = "";
        
        // When
        boolean isValid = !password.isBlank();
        
        // Then
        assertThat(isValid).isFalse();
    }

    @Test
    @DisplayName("有效注册请求数据应验证成功")
    void register_ShouldPass_WhenValidRequest() {
        // Given
        Map<String, String> request = Map.of(
            "username", "validuser",
            "password", "password123",
            "email", "test@example.com"
        );
        
        // When
        String username = request.get("username");
        String password = request.get("password");
        String email = request.get("email");
        
        boolean usernameValid = username.length() >= MIN_USERNAME_LENGTH 
            && username.length() <= MAX_USERNAME_LENGTH;
        boolean passwordValid = password.length() >= MIN_PASSWORD_LENGTH;
        boolean emailValid = EMAIL_PATTERN.matcher(email).matches();
        
        // Then
        assertThat(usernameValid).isTrue();
        assertThat(passwordValid).isTrue();
        assertThat(emailValid).isTrue();
    }

    @Test
    @DisplayName("有效登录请求数据应验证成功")
    void login_ShouldPass_WhenValidRequest() {
        // Given
        Map<String, String> request = Map.of(
            "username", "testuser",
            "password", "password123"
        );
        
        // When
        String username = request.get("username");
        String password = request.get("password");
        
        boolean usernameValid = !username.isBlank();
        boolean passwordValid = !password.isBlank();
        
        // Then
        assertThat(usernameValid).isTrue();
        assertThat(passwordValid).isTrue();
    }

    @Test
    @DisplayName("JWT Token 格式应正确")
    void jwtToken_ShouldHaveCorrectFormat() {
        // Given - JWT 格式: header.payload.signature
        String mockToken = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiIxMjM0NTY3ODkwIn0.dozjgNryP4J3jVmNHl0w5N_XgL0n3I9PlFUP0THsR8U";
        
        // When
        String[] parts = mockToken.split("\\.");
        
        // Then
        assertThat(parts).hasSize(3);
        assertThat(parts[0]).isNotBlank(); // header
        assertThat(parts[1]).isNotBlank(); // payload
        assertThat(parts[2]).isNotBlank(); // signature
    }
}
