package org.flowengine.monitor.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * WebSocket日志统计数据VO
 *
 * @author weihua
 */
@Data
public class WebSocketLogStatsVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 当前在线连接数
     */
    private Long onlineCount;

    /**
     * 今日总连接数
     */
    private Long todayTotalCount;

    /**
     * 今日在线用户数（去重）
     */
    private Long todayOnlineUserCount;

    /**
     * 今日断开连接数
     */
    private Long todayDisconnectCount;

    /**
     * 当前在线用户数
     */
    private Long onlineUserCount;

    /**
     * 当前在线IP数
     */
    private Long onlineIpCount;
}
