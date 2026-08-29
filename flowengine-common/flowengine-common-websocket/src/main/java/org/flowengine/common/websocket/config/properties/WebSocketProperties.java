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
     * 心跳检测间隔（秒），默认 60 秒
     */
    private Integer heartbeatInterval = 60;

    /**
     * 连接超时阈值（秒），超过此时间未收到心跳则清理，默认 180 秒
     */
    private Integer connectionTimeout = 180;

    /**
     * 是否强制要求客户端传入 instanceId，默认 false（服务端自动生成）
     */
    private Boolean requireInstanceId = false;
}
