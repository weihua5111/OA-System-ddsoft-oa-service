package org.flowengine.infrastructure.im.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * FlowEngine IM 配置属性类
 * 用于配置IM模块的各项参数
 *
 * @author ChenWeihua
 */
@ConfigurationProperties(prefix = "flowengine.im")
public record ImProperties(
    /** 启用IM模块功能开关 */
    boolean enabled,
    /** 启用WebSocket传输通道 */
    boolean websocketEnabled,
    /** 启用SSE传输通道 */
    boolean sseEnabled,
    /** 启用Redis Stream消息队列（需要Redis 5.0+，否则设为false） */
    boolean streamEnabled,
    /** SSE 连接超时时间配置（分钟）*/
    int sseTimeoutMinutes,
    /** SSE 心跳检测间隔时间配置（秒）*/
    int sseHeartbeatSeconds
) {
    public ImProperties {
        if (sseTimeoutMinutes <= 0) {
            sseTimeoutMinutes = 30;
        }
        if (sseHeartbeatSeconds <= 0) {
            sseHeartbeatSeconds = 30;
        }
    }

    public static ImProperties defaults() {
        return new ImProperties(true, true, true, true, 30, 30);
    }
}
