package org.flowengine.monitor.domain.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * WebSocket统计视图对象
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "WebSocket统计视图对象")
public class WebSocketStatsVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "总连接数")
    private long totalConnections;

    @Schema(description = "活跃连接数")
    private long activeConnections;

    @Schema(description = "空闲连接数")
    private long idleConnections;

    @Schema(description = "最大连接数")
    private long maxConnections;

    @Schema(description = "消息发送总数")
    private long messagesSent;

    @Schema(description = "消息接收总数")
    private long messagesReceived;

    @Schema(description = "错误总数")
    private long errorCount;

    @Schema(description = "当前用户最大连接数")
    private long currentUserConnections;

    @Schema(description = "当前IP最大连接数")
    private long currentIpConnections;

    @Schema(description = "每分钟连接次数")
    private long connectionsPerMinute;
}
