package org.flowengine.teable.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Teable 集成配置。
 *
 * 20261113-chenweihua：API key 只存服务端（env TEABLE_API_KEY 注入），
 * 前端与产物绝不持有——原半成品把 OA token 拼进 Teable URL 是凭据外带（审计 M5）。
 * api-key 无默认值：未配置时客户端 fail-closed 拒绝转发，不静默降级。
 */
@Data
@Component
@ConfigurationProperties(prefix = "flowengine.teable")
public class TeableProperties {

    /** Teable API 服务地址（standalone 镜像 NestJS 内部托管 NextJS，单端口 3000） */
    private String apiUrl = "http://localhost:3000";

    /** Teable API token（服务端持有，env TEABLE_API_KEY 注入；空则拒绝转发） */
    private String apiKey = "";

    /** 单次转发超时（秒） */
    private int timeoutSeconds = 30;

    /** base/table 元数据缓存 TTL（秒）：列表高频读、Teable 侧改动低频 */
    private int metadataCacheTtlSeconds = 60;

    /** 是否启用集成（未部署 Teable 的环境可关，Controller 返回明确提示） */
    private boolean enabled = true;
}