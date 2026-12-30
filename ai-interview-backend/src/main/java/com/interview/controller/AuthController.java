package com.interview.controller;

import com.interview.entity.User;
import com.interview.exception.ApiException;
import com.interview.service.RateLimitService;
import com.interview.service.UserService;
import com.interview.util.JwtUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

/**
 * 认证控制器
 * 处理用户注册、登录、获取用户信息等请求
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Slf4j
public class AuthController {

    private final UserService userService;
    private final JwtUtil jwtUtil;
    private final RateLimitService rateLimitService;

    /**
     * 用户注册
     */
    @PostMapping("/register")
    public ResponseEntity<?> register(@Valid @RequestBody RegisterRequest request,
                                      HttpServletRequest httpRequest) {
        rateLimitService.check("register:" + clientIp(httpRequest), 5, Duration.ofMinutes(10),
                "注册过于频繁，请稍后再试");
        User user = userService.register(
                request.getUsername(),
                request.getPassword(),
                request.getEmail());

        String token = jwtUtil.generateToken(user.getId(), user.getUsername());

        Map<String, Object> response = new HashMap<>();
        response.put("message", "注册成功");
        response.put("token", token);
        response.put("user", toUserResponse(user));

        return ResponseEntity.ok(response);
    }

    /**
     * 用户登录
     */
    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody LoginRequest request,
                                   HttpServletRequest httpRequest) {
        rateLimitService.check("login:" + clientIp(httpRequest), 10, Duration.ofMinutes(1),
                "登录过于频繁，请稍后再试");
        User user = userService.login(
                request.getUsername(),
                request.getPassword());

        String token = jwtUtil.generateToken(user.getId(), user.getUsername());

        Map<String, Object> response = new HashMap<>();
        response.put("message", "登录成功");
        response.put("token", token);
        response.put("user", toUserResponse(user));

        return ResponseEntity.ok(response);
    }

    private String clientIp(HttpServletRequest request) {
        // 只信任反向代理写入的地址。X-Forwarded-For 最左端可以由客户端伪造。
        String realIp = request.getHeader("X-Real-IP");
        if (realIp != null && !realIp.isBlank()) {
            return realIp.trim();
        }
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            String[] hops = forwarded.split(",");
            return hops[hops.length - 1].trim();
        }
        return request.getRemoteAddr();
    }

    /**
     * 获取当前登录用户信息
     */
    @GetMapping("/me")
    public ResponseEntity<?> getCurrentUser(@AuthenticationPrincipal UserDetails userDetails) {
        if (userDetails == null) {
            return ResponseEntity.status(401).body(Map.of(
                    "error", "未登录"));
        }

        User user = userService.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new RuntimeException("用户不存在"));

        return ResponseEntity.ok(toUserResponse(user));
    }

    /**
     * 刷新 Token
     */
    @PostMapping("/refresh")
    public ResponseEntity<?> refreshToken(@AuthenticationPrincipal UserDetails userDetails) {
        if (userDetails == null) {
            return ResponseEntity.status(401).body(Map.of(
                    "error", "未登录"));
        }

        User user = userService.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new RuntimeException("用户不存在"));

        String newToken = jwtUtil.generateToken(user.getId(), user.getUsername());

        return ResponseEntity.ok(Map.of(
                "token", newToken,
                "message", "Token 刷新成功"));
    }

    /**
     * 更新用户信息
     */
    @PutMapping("/profile")
    public ResponseEntity<?> updateProfile(
            @AuthenticationPrincipal UserDetails userDetails,
            @Valid @RequestBody UpdateProfileRequest request) {
        if (userDetails == null) {
            return ResponseEntity.status(401).body(Map.of(
                    "error", "未登录"));
        }

        try {
            User user = userService.findByUsername(userDetails.getUsername())
                    .orElseThrow(() -> new RuntimeException("用户不存在"));

            user = userService.updateUser(
                    user.getId(),
                    request.getNickname(),
                    request.getEmail(),
                    request.getAvatarUrl());

            return ResponseEntity.ok(Map.of(
                    "message", "更新成功",
                    "user", toUserResponse(user)));
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            log.error("更新用户信息失败: {}", e.getMessage());
            throw new ApiException(HttpStatus.BAD_REQUEST, "更新用户信息失败");
        }
    }

    /**
     * 修改密码
     */
    @PostMapping("/change-password")
    public ResponseEntity<?> changePassword(
            @AuthenticationPrincipal UserDetails userDetails,
            @Valid @RequestBody ChangePasswordRequest request) {
        if (userDetails == null) {
            return ResponseEntity.status(401).body(Map.of(
                    "error", "未登录"));
        }

        try {
            User user = userService.findByUsername(userDetails.getUsername())
                    .orElseThrow(() -> new RuntimeException("用户不存在"));

            userService.changePassword(
                    user.getId(),
                    request.getOldPassword(),
                    request.getNewPassword());

            return ResponseEntity.ok(Map.of(
                    "message", "密码修改成功"));
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            log.error("修改密码失败: {}", e.getMessage());
            throw new ApiException(HttpStatus.BAD_REQUEST, "修改密码失败");
        }
    }

    /**
     * 转换为用户响应对象
     */
    private Map<String, Object> toUserResponse(User user) {
        Map<String, Object> userMap = new HashMap<>();
        userMap.put("id", user.getId());
        userMap.put("username", user.getUsername());
        userMap.put("email", user.getEmail());
        userMap.put("nickname", user.getNickname());
        userMap.put("avatarUrl", user.getAvatarUrl());
        userMap.put("createdAt", user.getCreatedAt());
        return userMap;
    }

    // ============ 请求 DTO ============

    @Data
    public static class RegisterRequest {
        @NotBlank(message = "用户名不能为空")
        @Size(min = 3, max = 50, message = "用户名长度必须在3-50之间")
        private String username;

        @NotBlank(message = "密码不能为空")
        @Size(min = 6, max = 100, message = "密码长度必须在6-100之间")
        private String password;

        @Email(message = "邮箱格式不正确")
        private String email;
    }

    @Data
    public static class LoginRequest {
        @NotBlank(message = "用户名不能为空")
        private String username;

        @NotBlank(message = "密码不能为空")
        private String password;
    }

    @Data
    public static class UpdateProfileRequest {
        @Size(max = 100, message = "昵称长度不能超过100")
        private String nickname;

        @Email(message = "邮箱格式不正确")
        private String email;

        @Size(max = 500, message = "头像URL长度不能超过500")
        private String avatarUrl;
    }

    @Data
    public static class ChangePasswordRequest {
        @NotBlank(message = "原密码不能为空")
        private String oldPassword;

        @NotBlank(message = "新密码不能为空")
        @Size(min = 6, max = 100, message = "新密码长度必须在6-100之间")
        private String newPassword;
    }
}
