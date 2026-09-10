package org.flowengine.application.im.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 20250515-陈伟华-MQTT 配置属性
 * <p>
 * 功能说明：
 * 1. MQTT Broker 连接配置（EMQX/Mosquitto）
 * 2. 主题订阅配置
 * 3. QoS 配置
 * <p>
 * 配置示例（application.yml）：
 * <pre>
 * im:
 *   mqtt:
 *     enabled: true
 *     broker-url: tcp://localhost:1883
 *     username: admin
 *     password: public
 *     client-id-prefix: flowengine-im-server
 *     topic-prefix: im
 *     qos: 1
 *     clean-session: false
 *     connection-timeout: 30
 *     keep-alive-interval: 60
 * </pre>
 *
 * @author ChenWeihua, FlowEngine
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "flowengine.im.mqtt")
public class ImMqttProperties {

    /**
     * 是否启用 MQTT（默认 false）
     */
    private Boolean enabled = false;

    /**
     * MQTT Broker 地址
     * - TCP: tcp://localhost:1883
     * - WebSocket: ws://localhost:8083/mqtt
     * - SSL: ssl://localhost:8883
     */
    private String brokerUrl = "tcp://localhost:1883";

    /**
     * MQTT 用户名（可选）
     */
    private String username;

    /**
     * MQTT 密码（可选）
     */
    private String password;

    /**
     * 客户端 ID 前缀（实际 clientId = prefix + serverId）
     */
    private String clientIdPrefix = "flowengine-im-server";

    /**
     * 主题前缀（实际主题 = prefix/user/{userId} 或 prefix/group/{groupId}）
     */
    private String topicPrefix = "im";

    /**
     * QoS 级别
     * - 0: 最多一次（可能丢失）
     * - 1: 至少一次（可能重复）
     * - 2: 恰好一次（最可靠，性能最低）
     */
    private Integer qos = 1;

    /**
     * 是否清除会话（false = 保留离线消息）
     */
    private Boolean cleanSession = false;

    /**
     * 连接超时（秒）
     */
    private Integer connectionTimeout = 30;

    /**
     * 心跳间隔（秒）
     */
    private Integer keepAliveInterval = 60;

    /**
     * 自动重连
     */
    private Boolean automaticReconnect = true;

    /**
     * 最大飞行窗口（未确认消息数）
     */
    private Integer maxInflight = 10;

    /**
     * 遗嘱主题（客户端异常断开时发布）
     */
    private String willTopic;

    /**
     * 遗嘱消息
     */
    private String willMessage;

    /**
     * 遗嘱 QoS
     */
    private Integer willQos = 1;

    /**
     * 遗嘱保留标志
     */
    private Boolean willRetained = false;
}
