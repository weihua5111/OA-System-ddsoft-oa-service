package org.flowengine.monitor.domain.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 连接池统计视图对象
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "连接池统计视图对象")
public class ConnectionPoolStatsVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "连接池名称")
    private String poolName;

    @Schema(description = "连接池类型")
    private String poolType;

    @Schema(description = "最小空闲连接数")
    private int minIdle;

    @Schema(description = "最大连接数")
    private int maxPoolSize;

    @Schema(description = "当前活跃连接数")
    private int activeConnections;

    @Schema(description = "当前空闲连接数")
    private int idleConnections;

    @Schema(description = "等待获取连接的线程数")
    private int threadsAwaitingConnection;

    @Schema(description = "连接超时时间(ms)")
    private long connectionTimeout;

    @Schema(description = "空闲连接超时时间(ms)")
    private long idleTimeout;

    @Schema(description = "最大生命周期(ms)")
    private long maxLifetime;

    @Schema(description = "连接创建数")
    private long connectionsCreated;

    @Schema(description = "连接回收数")
    private long connectionsRetired;
}
