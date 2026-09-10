package org.flowengine.common.websocket.config.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * WebSocket 配置项
 *
 * @author zendwang
 */
@ConfigurationProperties("websocket")
@Data
public class WebSocketProperties {

    private Boolean enabled;

    /**
     * 路径
     */
    private String path;

    /**
     *  设置访问源地址
     */
    private String allowedOrigins;

    /**
     * 20260908-优化：心跳检测间隔（秒），默认 30 秒（更频繁的心跳，更快检测断线）
     */
    private Integer heartbeatInterval = 30;

    /**
     * 20260908-优化：连接超时阈值（秒），超过此时间未收到心跳则清理，默认 90 秒
     */
    private Integer connectionTimeout = 90;

    /**
     * 是否强制要求客户端传入 instanceId，默认 false（服务端自动生成）
     */
    private Boolean requireInstanceId = false;
}
