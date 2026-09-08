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
    /** 20260908-新增：启用MQTT传输通道（需要EMQX Broker） */
    boolean mqttEnabled,
    /** 20260908-新增：启用WebTransport传输通道（实验性技术） */
    boolean webtransportEnabled,
    /** SSE 连接超时时间配置（分钟）*/
    int sseTimeoutMinutes,
    /** SSE 心跳检测间隔时间配置（秒）*/
    int sseHeartbeatSeconds,
    /** 20260908-新增：启用动态配置 */
    boolean dynamicConfigEnabled,
    /** 20260908-新增：动态配置配置 */
    DynamicConfigProperties dynamicConfig
) {
    public ImProperties {
        if (sseTimeoutMinutes <= 0) {
            sseTimeoutMinutes = 30;
        }
        if (sseHeartbeatSeconds <= 0) {
            sseHeartbeatSeconds = 30;
        }
        if (dynamicConfig == null) {
            dynamicConfig = new DynamicConfigProperties();
        }
    }

    public static ImProperties defaults() {
        return new ImProperties(true, true, true, true, false, false, 30, 30, true, new DynamicConfigProperties());
    }
}

/**
 * 20260908-新增：动态配置属性
 */
class DynamicConfigProperties {
    /** 配置调整模式：auto（自动）、manual（手动） */
    private String mode = "auto";
    /** 在线用户数监控间隔（秒） */
    private long monitorInterval = 30;
    /** 配置调整的滞后因子（0-1），避免频繁调整 */
    private double adjustmentLag = 0.1;

    public DynamicConfigProperties() {
    }

    public String getMode() {
        return mode;
    }

    public void setMode(String mode) {
        this.mode = mode;
    }

    public long getMonitorInterval() {
        return monitorInterval;
    }

    public void setMonitorInterval(long monitorInterval) {
        this.monitorInterval = monitorInterval;
    }

    public double getAdjustmentLag() {
        return adjustmentLag;
    }

    public void setAdjustmentLag(double adjustmentLag) {
        this.adjustmentLag = adjustmentLag;
    }
}
