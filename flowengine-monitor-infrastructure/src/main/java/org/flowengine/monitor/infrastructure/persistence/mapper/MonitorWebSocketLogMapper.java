package org.flowengine.monitor.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.monitor.domain.model.aggregate.MonitorWebSocketLog;
import org.flowengine.monitor.infrastructure.persistence.po.MonitorWebSocketLogPO;

import java.util.Date;
import java.util.List;

/**
 * WebSocket连接日志Mapper
 * <p>M4 monitor 批：BaseMapper 改挂 PO（表映射注解只在基础设施侧），
 * 自定义 SQL 仍直接返回领域聚合（列名→属性映射与 MP 注解无关，行为不变）。
 *
 */
@Mapper
public interface MonitorWebSocketLogMapper extends BaseMapper<MonitorWebSocketLogPO> {

    /**
     * 20261219-chenweihua：显式列名替代 SELECT *，列集与 MonitorWebSocketLog 的 20 个字段一一对应。
     * 连接日志随在线连接持续增长，SELECT * 会把 disconnect_reason / location 这类大文本一并取回。
     */
    String COLUMNS = "id, session_id, user_id, user_name, dept_name, ip_address, location, browser, os, "
            + "device_type, client_key, connection_type, connect_time, disconnect_time, duration_seconds, "
            + "disconnect_reason, status, tenant_id, create_time, update_time";

    /**
     * 根据sessionId查询日志
     */
    @Select("SELECT " + COLUMNS + " FROM sys_websocket_connection_log WHERE session_id = #{sessionId} AND status = 'ONLINE' LIMIT 1")
    MonitorWebSocketLog selectBySessionIdOnline(@Param("sessionId") String sessionId);

    /**
     * 更新断开时间
     */
    @Update("UPDATE sys_websocket_connection_log SET disconnect_time = #{disconnectTime}, duration_seconds = #{durationSeconds}, disconnect_reason = #{disconnectReason}, status = #{status}, update_time = #{updateTime} WHERE session_id = #{sessionId} AND status = 'ONLINE'")
    int updateDisconnectInfo(@Param("sessionId") String sessionId,
                            @Param("disconnectTime") Date disconnectTime,
                            @Param("durationSeconds") Long durationSeconds,
                            @Param("disconnectReason") String disconnectReason,
                            @Param("status") String status,
                            @Param("updateTime") Date updateTime);

    /**
     * 查询用户的连接记录
     */
    @Select("SELECT " + COLUMNS + " FROM sys_websocket_connection_log WHERE user_id = #{userId} ORDER BY connect_time DESC LIMIT #{limit}")
    List<MonitorWebSocketLog> selectByUserId(@Param("userId") Long userId, @Param("limit") int limit);

    /**
     * 清理过期数据
     * DELETE 必须用 @Delete；误用 @Select 时无结果集，返回 null，
     * 调用方拆箱 int 会 NPE。
     */
    @Delete("DELETE FROM sys_websocket_connection_log WHERE connect_time < #{beforeTime}")
    int deleteOldLogs(@Param("beforeTime") Date beforeTime);

    /**
     * 统计在线用户数
     */
    @Select("SELECT COUNT(DISTINCT user_id) FROM sys_websocket_connection_log WHERE status = 'ONLINE'")
    long countOnlineUsers();

    /**
     * 统计在线连接数
     */
    @Select("SELECT COUNT(*) FROM sys_websocket_connection_log WHERE status = 'ONLINE'")
    long countOnlineConnections();

    /**
     * 分页查询连接日志（支持用户名和IP过滤）
     */
    @Select("<script>" +
            "SELECT " + COLUMNS + " FROM sys_websocket_connection_log WHERE 1=1 " +
            "<if test='userName != null and userName != \"\"'> AND user_name LIKE CONCAT('%', #{userName}, '%') </if>" +
            "<if test='ipAddress != null and ipAddress != \"\"'> AND ip_address LIKE CONCAT('%', #{ipAddress}, '%') </if>" +
            "ORDER BY connect_time DESC LIMIT #{pageSize} OFFSET #{offset}" +
            "</script>")
    List<MonitorWebSocketLog> selectLogsForPage(@Param("offset") int offset,
                                                @Param("pageSize") int pageSize,
                                                @Param("userName") String userName,
                                                @Param("ipAddress") String ipAddress);

    /**
     * 统计连接日志数量（支持用户名和IP过滤）
     */
    @Select("<script>" +
            "SELECT COUNT(*) FROM sys_websocket_connection_log WHERE 1=1 " +
            "<if test='userName != null and userName != \"\"'> AND user_name LIKE CONCAT('%', #{userName}, '%') </if>" +
            "<if test='ipAddress != null and ipAddress != \"\"'> AND ip_address LIKE CONCAT('%', #{ipAddress}, '%') </if>" +
            "<if test='minuteStart != null'> AND connect_time &gt;= #{minuteStart} </if>" +
            "<if test='minuteEnd != null'> AND connect_time &lt;= #{minuteEnd} </if>" +
            "</script>")
    long countLogs(@Param("userName") String userName,
                   @Param("ipAddress") String ipAddress,
                   @Param("minuteStart") Date minuteStart,
                   @Param("minuteEnd") Date minuteEnd);

    /**
     * 统计今日在线用户数（去重）
     */
    @Select("SELECT COUNT(DISTINCT user_id) FROM sys_websocket_connection_log WHERE connect_time &gt;= #{todayStart} AND status = 'ONLINE'")
    long countTodayOnlineUsers(@Param("todayStart") Date todayStart);

    /**
     * 统计今日总连接数
     */
    @Select("SELECT COUNT(*) FROM sys_websocket_connection_log WHERE connect_time &gt;= #{todayStart}")
    long countTodayTotalConnections(@Param("todayStart") Date todayStart);

    /**
     * 统计今日断开连接数
     */
    @Select("SELECT COUNT(*) FROM sys_websocket_connection_log WHERE disconnect_time &gt;= #{todayStart} AND status = 'OFFLINE'")
    long countTodayDisconnections(@Param("todayStart") Date todayStart);

    /**
     * 统计在线IP数（去重）
     */
    @Select("SELECT COUNT(DISTINCT ip_address) FROM sys_websocket_connection_log WHERE status = 'ONLINE'")
    long countOnlineIps();
}
