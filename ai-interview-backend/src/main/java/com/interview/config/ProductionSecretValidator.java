package com.interview.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 生产环境启动时检查关键密钥，避免带默认值或空值上线。
 */
@Component
@Profile("prod")
public class ProductionSecretValidator implements ApplicationRunner {

    private static final String INSECURE_JWT_DEFAULT =
            "ai-interview-secret-key-must-be-at-least-256-bits-long-for-hs256";

    @Value("${jwt.secret:}")
    private String jwtSecret;

    @Value("${llm.api-key:}")
    private String llmApiKey;

    @Value("${spring.datasource.password:}")
    private String dbPassword;

    @Value("${ai-service.internal-token:}")
    private String internalToken;

    @Override
    public void run(ApplicationArguments args) {
        requireSecret("JWT_SECRET", jwtSecret, 32);
        if (INSECURE_JWT_DEFAULT.equals(jwtSecret)) {
            throw new IllegalStateException("生产环境禁止使用默认 JWT_SECRET");
        }
        requireSecret("LLM_API_KEY", llmApiKey, 8);
        requireSecret("DB_PASSWORD", dbPassword, 8);
        requireSecret("INTERNAL_API_TOKEN", internalToken, 16);
    }

    private void requireSecret(String name, String value, int minLength) {
        if (!StringUtils.hasText(value) || value.trim().length() < minLength) {
            throw new IllegalStateException("生产环境缺少或过短的配置: " + name);
        }
        if (value.contains("replace-with") || value.contains("your-")) {
            throw new IllegalStateException("生产环境请替换示例配置: " + name);
        }
    }
}
