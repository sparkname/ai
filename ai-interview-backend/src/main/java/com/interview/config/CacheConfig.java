package com.interview.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

import java.time.Duration;

/**
 * 缓存配置类
 * 
 * 使用 Caffeine 作为本地缓存实现，提供高性能的内存缓存
 * 
 * 缓存策略：
 * - evaluations: 面试评估缓存，10分钟过期
 * - userStats: 用户统计缓存，5分钟过期
 * - interviewRecords: 面试记录缓存，3分钟过期
 */
@Configuration
@EnableCaching
public class CacheConfig {

    private static final Logger log = LoggerFactory.getLogger(CacheConfig.class);

    /**
     * 默认缓存管理器
     * 
     * 配置说明：
     * - expireAfterWrite: 写入后 10 分钟过期
     * - maximumSize: 最多缓存 1000 个条目
     * - recordStats: 开启统计信息（可用于监控）
     */
    @Bean
    @Primary
    public CacheManager cacheManager() {
        log.info("🗄️ 初始化 Caffeine 缓存管理器");
        
        CaffeineCacheManager cacheManager = new CaffeineCacheManager();
        
        // 默认缓存配置
        cacheManager.setCaffeine(Caffeine.newBuilder()
                .expireAfterWrite(Duration.ofMinutes(10))
                .maximumSize(1000)
                .recordStats()
                .removalListener((key, value, cause) -> 
                    log.debug("缓存移除: key={}, cause={}", key, cause))
        );
        
        // 注册缓存名称
        cacheManager.setCacheNames(java.util.List.of(
                "evaluations",      // 面试评估缓存
                "userStats",        // 用户统计缓存
                "interviewRecords"  // 面试记录缓存
        ));
        
        return cacheManager;
    }
    
    /**
     * 评估专用缓存管理器（可选，更精细的控制）
     * 
     * 评估数据变化不频繁，可以缓存更长时间
     */
    @Bean("evaluationCacheManager")
    public CacheManager evaluationCacheManager() {
        CaffeineCacheManager cacheManager = new CaffeineCacheManager("evaluations");
        cacheManager.setCaffeine(Caffeine.newBuilder()
                .expireAfterWrite(Duration.ofMinutes(30))  // 评估数据缓存 30 分钟
                .maximumSize(500)
                .recordStats()
        );
        return cacheManager;
    }
    
    /**
     * 用户统计专用缓存管理器（可选）
     * 
     * 统计数据更新频率较低，但访问频繁
     */
    @Bean("userStatsCacheManager")
    public CacheManager userStatsCacheManager() {
        CaffeineCacheManager cacheManager = new CaffeineCacheManager("userStats");
        cacheManager.setCaffeine(Caffeine.newBuilder()
                .expireAfterWrite(Duration.ofMinutes(5))  // 统计数据缓存 5 分钟
                .maximumSize(200)
                .recordStats()
        );
        return cacheManager;
    }
}
