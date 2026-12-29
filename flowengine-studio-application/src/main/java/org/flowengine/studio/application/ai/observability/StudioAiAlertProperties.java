package org.flowengine.studio.application.ai.observability;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Studio AI 生成链路告警阈值配置（STUDIO-AI-17）。
 * <p>
 * 统一口径：类内字段均带开箱即用默认值（配置文件可不写）；Spring Boot 配置
 * （application*.yml 的 {@code flowengine.studio.ai.alerts.*}）与同名环境变量
 * （如 {@code FLOWENGINE_STUDIO_AI_ALERTS_FAILURE_RATE_THRESHOLD}）存在时按 Spring 属性优先级覆盖默认值，
 * 不强制任何配置项。规则清单与运维动作见 {@code spec/observability/studio-ai-alerts.json}。
 * 20261228-chenweihua STUDIO-AI-17
 */
@Data
@Component
@ConfigurationProperties(prefix = "flowengine.studio.ai.alerts")
public class StudioAiAlertProperties {

    /** 告警评估总开关（默认开启）。 */
    private boolean enabled = true;

    /** 评估时间窗（秒），同时用于成本突增的当前/上一等长窗口（默认 300 秒）。 */
    private int windowSeconds = 300;

    /** 模型超时（errorCode=MODEL_TIMEOUT）在时间窗内的触发次数阈值（默认 3 次）。 */
    private int modelTimeoutCount = 3;

    /** 失败率阈值：时间窗内 FAILED /(SUCCEEDED+FAILED) >= 该值触发（默认 0.2；CANCELLED 不计入分母）。 */
    private double failureRateThreshold = 0.2d;

    /** 失败率最小样本数：时间窗内 SUCCEEDED+FAILED 少于此值时不评估失败率（默认 5）。 */
    private int failureRateMinRuns = 5;

    /** 成本突增倍数：当前窗口估算成本 >= 上一等长窗口 * 该值且达到最小金额时触发（默认 3.0）。 */
    private double costSpikeMultiplier = 3.0d;

    /** 成本突增最小金额（USD）：当前窗口估算成本低于该值不触发（默认 0.5；价格表未配置时成本恒 0）。 */
    private double costSpikeMinUsd = 0.5d;

    /** 队列积压阈值：等待队列长度 >= 该值触发（默认 64，与 queue-capacity 默认 128 的 50% 对齐）。 */
    private int queueBacklogThreshold = 64;

    /** 同一规则告警日志冷却秒数（默认 60 秒，避免持续故障刷屏；不影响 evaluate 返回值）。 */
    private int cooldownSeconds = 60;
}
