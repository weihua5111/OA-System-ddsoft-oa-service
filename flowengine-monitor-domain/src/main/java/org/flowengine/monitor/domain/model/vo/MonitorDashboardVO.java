package org.flowengine.monitor.domain.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.Map;

/**
 * 监控仪表盘视图对象
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "监控仪表盘视图对象")
public class MonitorDashboardVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "系统健康状态")
    private SystemHealthVO health;

    @Schema(description = "JVM内存信息")
    private Map<String, Object> jvmMemory;

    @Schema(description = "JVM GC信息")
    private Map<String, Object> jvmGc;

    @Schema(description = "线程统计")
    private Map<String, Object> threadStats;

    @Schema(description = "数据库连接池统计")
    private ConnectionPoolStatsVO connectionPoolStats;

    @Schema(description = "缓存信息")
    private CacheInfoVO cacheInfo;

    @Schema(description = "在线用户数")
    private long onlineUsers;

    @Schema(description = "系统负载")
    private Map<String, Object> systemLoad;
}
