package com.orbro.vms.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCache;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.cache.support.SimpleCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Cấu hình Caffeine Cache cho danh sách camera và chi tiết camera.
 * - "cameras": Cache toàn bộ danh sách, hết hạn sau 60 giây.
 * - "camera-detail": Cache chi tiết từng camera, hết hạn sau 30 giây.
 */
@Configuration
@ConditionalOnProperty(name = "spring.cache.type", havingValue = "caffeine")
public class CacheConfig {

    @Bean
    public CacheManager cacheManager() {
        SimpleCacheManager manager = new SimpleCacheManager();

        CaffeineCache camerasCache = new CaffeineCache("cameras", Caffeine.newBuilder().maximumSize(100).expireAfterWrite(60, TimeUnit.SECONDS).recordStats().build());

        CaffeineCache cameraDetailCache = new CaffeineCache("camera-detail", Caffeine.newBuilder().maximumSize(500).expireAfterWrite(30, TimeUnit.SECONDS).recordStats().build());

        manager.setCaches(List.of(camerasCache, cameraDetailCache));

        return manager;
    }
}
