package org.flowengine.domain.model.im.aggregate;

import lombok.Getter;

import java.time.LocalDateTime;

/**
 * 系统消息聚合根
 * 用于小助手/系统通知消息
 *
 * @author ChenWeihua
 */
@Getter
public class SysMessage {

    private String msgId;
    private String userId;
    private String toUserId;
    private Integer titleId;
    private String title;
    private String content;
    private String contentUrl;
    private String contentType;
    private LocalDateTime timestamp;
    private boolean read;
    private boolean received;
    private String logId;

    public SysMessage() {
        this.read = false;
        this.received = true;
        this.timestamp = LocalDateTime.now();
    }

    // ==================== 显式Getter方法（JDK 25 + proc=full兼容）====================

    public String getMsgId() {
        return msgId;
    }

    public String getUserId() {
        return userId;
    }

    public String getToUserId() {
        return toUserId;
    }

    public Integer getTitleId() {
        return titleId;
    }

    public String getTitle() {
        return title;
    }

    public String getContent() {
        return content;
    }

    public String getContentUrl() {
        return contentUrl;
    }

    public String getContentType() {
        return contentType;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    public boolean isRead() {
        return read;
    }

    public boolean isReceived() {
        return received;
    }

    public String getLogId() {
        return logId;
    }

    // ==================== 静态工厂方法 ====================

    public static SysMessage create(String msgId, String userId, String toUserId,
                                   String title, String content, String contentType) {
        SysMessage msg = new SysMessage();
        msg.msgId = msgId;
        msg.userId = userId;
        msg.toUserId = toUserId;
        msg.title = title;
        msg.content = content;
        msg.contentType = contentType;
        msg.timestamp = LocalDateTime.now();
        return msg;
    }

    public void markAsRead() {
        this.read = true;
    }

    public void markAsReceived() {
        this.received = true;
    }

    public boolean isMine(String userId) {
        return this.toUserId != null && this.toUserId.equals(userId);
    }

    public void setMsgId(String msgId) {
        this.msgId = msgId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public void setToUserId(String toUserId) {
        this.toUserId = toUserId;
    }

    public void setTitleId(Integer titleId) {
        this.titleId = titleId;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public void setContentUrl(String contentUrl) {
        this.contentUrl = contentUrl;
    }

    public void setContentType(String contentType) {
        this.contentType = contentType;
    }

    public void setTimestamp(LocalDateTime timestamp) {
        this.timestamp = timestamp;
    }

    public void setRead(boolean read) {
        this.read = read;
    }

    public void setReceived(boolean received) {
        this.received = received;
    }

    public void setLogId(String logId) {
        this.logId = logId;
    }
}
