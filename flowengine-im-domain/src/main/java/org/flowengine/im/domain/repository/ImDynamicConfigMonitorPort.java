package org.flowengine.im.domain.repository;

import java.util.Map;

/**
 * IM 动态配置监控端口（20261209 R6-5 端口化）。
 *
 * <p>应用层此前直接注入 {@code org.flowengine.infrastructure.im.config.ImDynamicConfigMonitor}。
 * 这里只抽应用层实际调用的 4 个方法。
 */
public interface ImDynamicConfigMonitorPort {

    /** 手动触发一次在线规模巡检并调整档位。 */
    void manualCheckAndAdjust();

    /** 设置巡检间隔（秒）。 */
    void setMonitorIntervalSeconds(long intervalSeconds);

    /** 设置调整滞后比例。 */
    void setAdjustmentLag(double lag);

    /** 监控运行统计（键值口径与实现类一致）。 */
    Map<String, Object> getStats();
}
