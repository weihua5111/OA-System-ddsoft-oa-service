package org.flowengine.adapter.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.web.reactive.function.client.WebClient;

/**
 * 适配器层 Spring 配置
 *
 * 配置内容：
 * - WebClient（用于 HTTP 客户端适配器）
 * - 其他适配器相关 Bean
 *
 * 注意：Redis 操作使用 ruoyi-common-redis 提供的 StringRedisTemplate 和 RedisTemplate，
 * 由 RedissonConnectionFactory 驱动，与 Spring Data Redis 3.x 完全兼容。
 * <p>
 * 配置开关：flowengine.adapter.enabled（默认true）
 *
 * @author 陈伟华
 * @date 2026-04-09
 */
@AutoConfiguration
@Slf4j
@RequiredArgsConstructor
public class AdapterConfiguration {

    /**
     * 创建 WebClient.Builder
     * 用于外部 HTTP 服务调用
     */
    @Bean
    public WebClient.Builder webClientBuilder() {
        return WebClient.builder()
                .codecs(configurer -> configurer.defaultCodecs().maxInMemorySize(16 * 1024 * 1024)); // 16MB
    }

    /**
     * 创建默认 WebClient 实例
     */
    @Bean
    public WebClient webClient(WebClient.Builder builder) {
        return builder
                .baseUrl("http://localhost:8080")
                .defaultHeader("Content-Type", "application/json")
                .build();
    }
}
