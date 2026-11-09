package org.flowengine.im.domain.model.aggregate;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * IM系统消息聚合根
 *
 * @author 陈伟华
 */
public class ImSysMessage implements Serializable {

    private static final long serialVersionUID = 1L;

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

    public ImSysMessage() {}

    public String getMsgId() { return msgId; }
    public void setMsgId(String msgId) { this.msgId = msgId; }
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public String getToUserId() { return toUserId; }
    public void setToUserId(String toUserId) { this.toUserId = toUserId; }
    public Integer getTitleId() { return titleId; }
    public void setTitleId(Integer titleId) { this.titleId = titleId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public String getContentUrl() { return contentUrl; }
    public void setContentUrl(String contentUrl) { this.contentUrl = contentUrl; }
    public String getContentType() { return contentType; }
    public void setContentType(String contentType) { this.contentType = contentType; }
    public LocalDateTime getTimestamp() { return timestamp; }
    public void setTimestamp(LocalDateTime timestamp) { this.timestamp = timestamp; }
    public boolean isRead() { return read; }
    public void setRead(boolean read) { this.read = read; }
    public boolean isReceived() { return received; }
    public void setReceived(boolean received) { this.received = received; }
    public String getLogId() { return logId; }
    public void setLogId(String logId) { this.logId = logId; }

    public static ImSysMessage create(String msgId, String userId, String toUserId,
                                    String title, String content, String contentType) {
        return create(msgId, userId, toUserId, title, content, contentType, null);
    }

    /**
     * 20261109-chenweihua：带跳转地址的创建重载。
     * <p>
     * 为什么要有这个重载：系统消息需要「点击进详情页」（如超级表单详情页），
     * contentUrl 字段本来就在表里，但旧的 create() 不接受它，
     * 调用方只能先 create 再 setContentUrl —— 那样 save() 之前容易漏掉。
     */
    public static ImSysMessage create(String msgId, String userId, String toUserId,
                                    String title, String content, String contentType,
                                    String contentUrl) {
        ImSysMessage msg = new ImSysMessage();
        msg.msgId = msgId;
        msg.userId = userId;
        msg.toUserId = toUserId;
        msg.title = title;
        msg.content = content;
        msg.contentType = contentType;
        msg.contentUrl = contentUrl;
        msg.timestamp = LocalDateTime.now();
        return msg;
    }

    public void markAsRead() { this.read = true; }
    public void markAsReceived() { this.received = true; }
    public boolean isMine(String userId) {
        return toUserId != null && toUserId.equals(userId);
    }
}
