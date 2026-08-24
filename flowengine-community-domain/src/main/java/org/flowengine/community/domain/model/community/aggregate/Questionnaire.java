package org.flowengine.community.domain.model.community.aggregate;

import java.time.LocalDateTime;

/**
 * 问卷聚合根
 */
public class Questionnaire {

    private Long id;
    private String title;
    private String description;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private String state;
    private String anonymous;
    private Integer submittedCount;
    private String userId;
    private String userName;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;

    public Questionnaire() {
    }

    public Questionnaire(Long id) {
        this.id = id;
    }

    public void publish() {
        this.state = "published";
    }

    public void close() {
        this.state = "closed";
    }

    public void incrementSubmitted() {
        if (this.submittedCount == null) {
            this.submittedCount = 0;
        }
        this.submittedCount++;
    }

    public boolean isActive() {
        LocalDateTime now = LocalDateTime.now();
        boolean afterStart = startTime == null || !now.isBefore(startTime);
        boolean beforeEnd = endTime == null || now.isBefore(endTime);
        return "published".equals(state) && afterStart && beforeEnd;
    }

    // Getters and Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public LocalDateTime getStartTime() { return startTime; }
    public void setStartTime(LocalDateTime startTime) { this.startTime = startTime; }
    public LocalDateTime getEndTime() { return endTime; }
    public void setEndTime(LocalDateTime endTime) { this.endTime = endTime; }
    public String getState() { return state; }
    public void setState(String state) { this.state = state; }
    public String getAnonymous() { return anonymous; }
    public void setAnonymous(String anonymous) { this.anonymous = anonymous; }
    public Integer getSubmittedCount() { return submittedCount; }
    public void setSubmittedCount(Integer submittedCount) { this.submittedCount = submittedCount; }
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public String getUserName() { return userName; }
    public void setUserName(String userName) { this.userName = userName; }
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
}
