package org.flowengine.community.domain.model.community.aggregate;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * 社区通知聚合根
 * <p>
 * 通知是社区模块的聚合根，包含通知的完整业务逻辑。
 * </p>
 *
 * @author 陈伟华
 * @since JDK 25
 */
public class Notice {

    private Long id;
    private String type;
    private String title;
    private String content;
    private String sourceType;
    private String sourceId;
    private String sourceUserId;
    private String sourceUserName;
    private String targetUserId;
    private String url;
    private String isRead;
    private LocalDateTime readTime;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
    private String tenantCode;

    public Notice() {
    }

    public Notice(Long id) {
        this.id = Objects.requireNonNull(id, "通知ID不能为空");
    }

    public static Notice create(String type, String title, String content,
                                String sourceUserId, String sourceUserName,
                                String targetUserId, String url) {
        Notice notice = new Notice();
        notice.type = type;
        notice.title = title;
        notice.content = content;
        notice.sourceUserId = sourceUserId;
        notice.sourceUserName = sourceUserName;
        notice.targetUserId = targetUserId;
        notice.url = url;
        notice.isRead = "0";
        return notice;
    }

    public void markAsRead() {
        this.isRead = "1";
        this.readTime = LocalDateTime.now();
    }

    public boolean isRead() {
        return "1".equals(this.isRead);
    }

    public boolean isUnread() {
        return "0".equals(this.isRead);
    }

    // Getters and Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public String getSourceId() { return sourceId; }
    public void setSourceId(String sourceId) { this.sourceId = sourceId; }
    public String getSourceUserId() { return sourceUserId; }
    public void setSourceUserId(String sourceUserId) { this.sourceUserId = sourceUserId; }
    public String getSourceUserName() { return sourceUserName; }
    public void setSourceUserName(String sourceUserName) { this.sourceUserName = sourceUserName; }
    public String getTargetUserId() { return targetUserId; }
    public void setTargetUserId(String targetUserId) { this.targetUserId = targetUserId; }
    public String getUrl() { return url; }
    public void setUrl(String url) { this.url = url; }
    public String getIsRead() { return isRead; }
    public void setIsRead(String isRead) { this.isRead = isRead; }
    public LocalDateTime getReadTime() { return readTime; }
    public void setReadTime(LocalDateTime readTime) { this.readTime = readTime; }
    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }
    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
    public String getUpdateBy() { return updateBy; }
    public void setUpdateBy(String updateBy) { this.updateBy = updateBy; }
    public LocalDateTime getUpdateTime() { return updateTime; }
    public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }
    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
    public String getTenantCode() { return tenantCode; }
    public void setTenantCode(String tenantCode) { this.tenantCode = tenantCode; }
}
