package org.flowengine.domain.model.im.aggregate;

import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.domain.model.im.value.ChatType;
import org.flowengine.domain.model.im.value.MessageContentType;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * IM消息实体
 * 管理即时通讯消息
 *
 * @author 陈伟华
 * @since JDK 25
 * @note 20260409-AI优化：移除 MyBatis-Plus 注解，保持领域模型纯净
 */
@Data
public class Message implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 消息ID */
    private String id;

    /** 会话ID */
    private String sessionId;

    /** 发送者用户ID */
    private String fromUserId;

    /** 接收者用户ID或群组ID */
    private String toId;

    /** 消息类型: single-单聊 group-群聊 */
    private String messageType;

    /** 消息内容 */
    private String content;

    /** 消息格式: text-文本 image-图片 file-文件等 */
    private String contentFormat;

    /** 发送者用户ID (Long类型，用于精确匹配) */
    private Long senderId;

    /** 发送者名称 */
    private String senderName;

    /** 发送者头像 */
    private String senderAvatar;

    /** 回复消息ID */
    private String replyMessageId;

    /** 消息状态: sent-已发送 delivered-已送达 read-已读 */
    private String messageStatus;

    /** 是否已读: 0-未读 1-已读 */
    private String isRead;

    /** 客户端消息ID (用于去重) */
    private String clientMsgId;

    /** 附件列表(JSON格式) */
    private List<String> attachments;

    /** 扩展信息(JSON格式) */
    private String extData;

    /** 发送时间 */
    private LocalDateTime sendTime;

    /** 阅读状态: 0-未读 1-已读 */
    private String readStatus;

    /** 删除标志: 0-正常 1-删除 */
    private String delFlag;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 备注 */
    private String remark;

    // ==================== 业务方法 ====================

    /**
     * 获取消息ID
     */
    public String getMsgId() {
        return this.id;
    }

    public void setMsgId(String msgId) {
        this.id = msgId;
    }

    public void setType(String messageType) {
        this.messageType = messageType;
    }

    public void setTimestamp(Long timestamp) {
        if (timestamp != null) {
            this.sendTime = java.time.LocalDateTime.ofInstant(
                java.time.Instant.ofEpochMilli(timestamp),
                java.time.ZoneId.systemDefault()
            );
        }
    }

    /**
     * 判断是否为群聊消息
     */
    public boolean isGroupMessage() {
        return "group".equals(messageType);
    }

    /**
     * 判断是否为单聊消息
     */
    public boolean isSingleMessage() {
        return "single".equals(messageType);
    }

    /**
     * 判断消息是否由指定用户发送
     */
    public boolean isMine(String userId) {
        if (this.senderId != null) {
            try {
                return this.senderId.equals(Long.parseLong(userId));
            } catch (NumberFormatException e) {
                return this.fromUserId != null && this.fromUserId.equals(userId);
            }
        }
        return this.fromUserId != null && this.fromUserId.equals(userId);
    }

    /**
     * 标记为已读
     */
    public void markAsRead() {
        this.readStatus = "1";
        this.isRead = "1";
    }

    /**
     * 撤回消息
     */
    public void withdraw() {
        this.delFlag = "1";
    }

    /**
     * 删除消息
     */
    public void delete() {
        this.delFlag = "1";
    }

    /**
     * 检查消息是否已撤回
     */
    public boolean isWithdrawn() {
        return "1".equals(this.delFlag);
    }

    /**
     * 获取消息内容类型（兼容旧接口）
     */
    public String getContentType() {
        return this.contentFormat;
    }

    /**
     * 发送消息（静态工厂方法）
     */
    public static Message send(long msgId, String fromId, String toUserId, String msgSourceId,
                              ChatType chatType, String content, MessageContentType contentType,
                              int msgSourceType, String replyCid, String replyContent, String operatorUserId) {
        Message message = new Message();
        message.id = String.valueOf(msgId);
        message.fromUserId = fromId;
        message.toId = toUserId;
        message.sessionId = msgSourceId;
        message.messageType = chatType.isGroup() ? "group" : "single";
        message.content = content;
        message.contentFormat = contentType != null ? contentType.code() : "text";
        message.sendTime = LocalDateTime.now();
        message.readStatus = "0";
        message.isRead = "0";
        message.messageStatus = "sent";
        message.createBy = operatorUserId;
        return message;
    }
}
