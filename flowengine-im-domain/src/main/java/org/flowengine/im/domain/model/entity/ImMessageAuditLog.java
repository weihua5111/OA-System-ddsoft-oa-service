package org.flowengine.im.domain.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * IM消息审计日志实体
 *
 * @author FlowEngine
 * @date 2026-09-12
 */
@Data
@TableName("im_message_audit_log")
public class ImMessageAuditLog {

    /**
     * 主键ID
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 操作类型：SEND/WITHDRAW/DELETE/READ
     */
    private String operation;

    /**
     * 消息ID
     */
    private String msgId;

    /**
     * 客户端消息ID
     */
    private String clientMsgId;

    /**
     * 会话ID
     */
    private String sessionId;

    /**
     * 发送者ID
     */
    private String fromUserId;

    /**
     * 发送者用户名
     */
    private String fromUsername;

    /**
     * 接收者ID
     */
    private String toUserId;

    /**
     * 接收者用户名
     */
    private String toUsername;

    /**
     * 消息内容
     */
    private String content;

    /**
     * 消息类型
     */
    private String contentType;

    /**
     * 会话类型：friend/group
     */
    private String chatType;

    /**
     * 操作时间
     */
    private LocalDateTime operationTime;

    /**
     * 操作IP
     */
    private String ipAddress;

    /**
     * 用户代理
     */
    private String userAgent;

    /**
     * 操作状态：SUCCESS/FAILED
     */
    private String status;

    /**
     * 错误信息
     */
    private String errorMessage;

    /**
     * 扩展数据
     */
    private String extraData;
}
