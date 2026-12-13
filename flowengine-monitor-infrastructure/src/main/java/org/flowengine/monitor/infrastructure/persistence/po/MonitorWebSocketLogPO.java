package org.flowengine.monitor.infrastructure.persistence.po;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.util.Date;
import lombok.Data;

/** sys_websocket_connection_log 持久化对象（M4 monitor 批：表映射注解只允许出现在基础设施侧，注解与列集与纯化前实体逐字一致）。 */
@Data
@TableName("sys_websocket_connection_log")
public class MonitorWebSocketLogPO {

    /** 主键ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 会话ID */
    private String sessionId;

    /** 用户ID */
    private Long userId;

    /** 用户账号 */
    private String userName;

    /** 部门名称 */
    private String deptName;

    /** IP地址 */
    private String ipAddress;

    /** 登录地点 */
    private String location;

    /** 浏览器类型 */
    private String browser;

    /** 操作系统 */
    private String os;

    /** 设备类型 */
    private String deviceType;

    /** 客户端标识 */
    private String clientKey;

    /** 连接类型: IM_CHAT, NOTIFICATION, PROXY */
    private String connectionType;

    /** 连接时间 */
    private Date connectTime;

    /** 断开时间 */
    private Date disconnectTime;

    /** 连接时长(秒) */
    private Long durationSeconds;

    /** 断开原因 */
    private String disconnectReason;

    /** 状态: ONLINE, OFFLINE, EXPIRED */
    private String status;

    /** 租户编号 */
    private String tenantId;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private Date createTime;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Date updateTime;
}
