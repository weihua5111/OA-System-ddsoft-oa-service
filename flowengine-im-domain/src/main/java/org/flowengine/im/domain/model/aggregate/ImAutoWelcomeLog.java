package org.flowengine.im.domain.model.aggregate;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * ImAutoWelcomeLog - Welcome Message Send Log Aggregate Root
 *
 * @author 陈伟华
 */
public class ImAutoWelcomeLog implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long logId;
    private String welcomeId;
    private Long userId;
    private Long toUserId;
    private String groupId;
    private String sessionId;
    private String welcomeContent;
    private LocalDateTime sendTime;
    private Boolean isRead;
    private LocalDateTime readTime;
    private LocalDateTime createTime;

    public ImAutoWelcomeLog() {
    }

    public void markAsRead() {
        this.isRead = true;
        this.readTime = LocalDateTime.now();
    }

    public Long getLogId() {
        return logId;
    }

    public void setLogId(Long logId) {
        this.logId = logId;
    }

    public String getWelcomeId() {
        return welcomeId;
    }

    public void setWelcomeId(String welcomeId) {
        this.welcomeId = welcomeId;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public Long getToUserId() {
        return toUserId;
    }

    public void setToUserId(Long toUserId) {
        this.toUserId = toUserId;
    }

    public String getGroupId() {
        return groupId;
    }

    public void setGroupId(String groupId) {
        this.groupId = groupId;
    }

    public String getSessionId() {
        return sessionId;
    }

    public void setSessionId(String sessionId) {
        this.sessionId = sessionId;
    }

    public String getWelcomeContent() {
        return welcomeContent;
    }

    public void setWelcomeContent(String welcomeContent) {
        this.welcomeContent = welcomeContent;
    }

    public LocalDateTime getSendTime() {
        return sendTime;
    }

    public void setSendTime(LocalDateTime sendTime) {
        this.sendTime = sendTime;
    }

    public Boolean getIsRead() {
        return isRead;
    }

    public void setIsRead(Boolean isRead) {
        this.isRead = isRead;
    }

    public LocalDateTime getReadTime() {
        return readTime;
    }

    public void setReadTime(LocalDateTime readTime) {
        this.readTime = readTime;
    }

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }
}
