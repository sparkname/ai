package com.interview.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.retry.annotation.EnableRetry;

/**
 * 重试机制配置
 * 启用 Spring Retry 支持
 */
@Configuration
@EnableRetry
public class RetryConfig {
    // Spring Retry 通过 @EnableRetry 注解启用
    // 具体的重试策略在各个 Service 中通过 @Retryable 注解配置
}
