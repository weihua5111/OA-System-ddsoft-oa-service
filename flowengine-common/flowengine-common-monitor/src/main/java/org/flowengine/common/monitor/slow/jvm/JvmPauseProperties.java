package org.flowengine.common.monitor.slow.jvm;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * JVM GC 停顿留痕配置（前缀 flowengine.slow-log.jvm）。
 *
 * <p>20261219-chenweihua：只记录单次停顿 ≥ 阈值的 GC 事件，默认 1000ms；
 * 异步有界队列落库，队列满即丢弃计数，绝不阻塞 GC 通知线程或业务线程。
 */
@Data
@ConfigurationProperties(prefix = "flowengine.slow-log.jvm")
public class JvmPauseProperties {

    /** 总开关：关闭后自动配置整体不装配 */
    private boolean enabled = true;

    /** 单次 GC 停顿阈值（ms）：GcInfo#getDuration ≥ 该值才落库 */
    private long pauseThresholdMs = 1000L;

    /** 落库队列容量：满了直接丢弃并计数告警 */
    private int queueCapacity = 1000;

    /** 留痕表保留天数：每小时最多清理一次 */
    private int retentionDays = 7;
}
