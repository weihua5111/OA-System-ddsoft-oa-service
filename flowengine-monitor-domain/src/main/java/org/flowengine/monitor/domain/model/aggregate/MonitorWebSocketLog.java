package org.flowengine.monitor.domain.model.aggregate;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;
import java.io.Serializable;
import java.util.Date;

/**
 * WebSocket连接日志实体
 *
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("sys_websocket_connection_log")
public class MonitorWebSocketLog implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键ID
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 会话ID
     */
    private String sessionId;

    /**
     * 用户ID
     */
    private Long userId;

    /**
     * 用户账号
     */
    private String userName;

    /**
     * 部门名称
     */
    private String deptName;

    /**
     * IP地址
     */
    private String ipAddress;

    /**
     * 登录地点
     */
    private String location;

    /**
     * 浏览器类型
     */
    private String browser;

    /**
     * 操作系统
     */
    private String os;

    /**
     * 设备类型
     */
    private String deviceType;

    /**
     * 客户端标识
     */
    private String clientKey;

    /**
     * 连接类型: IM_CHAT, NOTIFICATION, PROXY
     */
    private String connectionType;

    /**
     * 连接时间
     */
    private Date connectTime;

    /**
     * 断开时间
     */
    private Date disconnectTime;

    /**
     * 连接时长(秒)
     */
    private Long durationSeconds;

    /**
     * 断开原因
     */
    private String disconnectReason;

    /**
     * 状态: ONLINE, OFFLINE, EXPIRED
     */
    private String status;

    /**
     * 租户编号
     */
    private String tenantId;

    /**
     * 创建时间
     */
    @TableField(fill = FieldFill.INSERT)
    private Date createTime;

    /**
     * 更新时间
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Date updateTime;

    // 20261212-chenweihua 连接上线缺省与在线时长派生收进实体，判定单一真源；落库编排仍留领域服务
    public void markConnected() {
        this.connectTime = new Date();
        this.status = "ONLINE";
    }

    // 20261212-chenweihua 在线时长按秒截断沿用原领域服务口径；connectTime 为 null 时 NPE 属存量语义不修
    public long durationSecondsAt(Date disconnectTime) {
        return (disconnectTime.getTime() - connectTime.getTime()) / 1000;
    }
}
