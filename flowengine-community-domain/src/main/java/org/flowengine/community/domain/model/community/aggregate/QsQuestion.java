package org.flowengine.community.domain.model.community.aggregate;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * 问卷问题聚合根
 * <p>
 * 问卷问题是问卷模块的聚合根，包含问题的完整业务逻辑。
 * </p>
 *
 * @author 陈伟华
 * @since JDK 25
 */
public class QsQuestion {

    private Long id;
    private String userId;
    private String title;
    private String comment;
    private String content;
    private String tag;
    private String accessFlag;
    private String columnId;
    private String classId;
    private String topFlag;
    private LocalDateTime topDate;
    private String topBy;
    private String eliteFlag;
    private LocalDateTime eliteDate;
    private String eliteBy;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
    private String tenantCode;

    public QsQuestion() {
    }

    public QsQuestion(Long id) {
        this.id = Objects.requireNonNull(id, "问题ID不能为空");
    }

    public static QsQuestion create(String userId, String title, String content) {
        QsQuestion question = new QsQuestion();
        question.userId = userId;
        question.title = title;
        question.comment = content;
        question.content = content;
        question.accessFlag = "1";
        question.topFlag = "0";
        question.eliteFlag = "0";
        return question;
    }

    public void pin(String operatorId) {
        this.topFlag = "1";
        this.topDate = LocalDateTime.now();
        this.topBy = operatorId;
    }

    public void unpin(String operatorId) {
        this.topFlag = "0";
        this.topDate = LocalDateTime.now();
        this.topBy = operatorId;
    }

    public void markElite(String operatorId) {
        this.eliteFlag = "1";
        this.eliteDate = LocalDateTime.now();
        this.eliteBy = operatorId;
    }

    public void unmarkElite(String operatorId) {
        this.eliteFlag = "0";
        this.eliteDate = LocalDateTime.now();
        this.eliteBy = operatorId;
    }

    public boolean isPinned() {
        return "1".equals(this.topFlag);
    }

    public boolean isElite() {
        return "1".equals(this.eliteFlag);
    }

    // Getters and Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public String getTag() { return tag; }
    public void setTag(String tag) { this.tag = tag; }
    public String getAccessFlag() { return accessFlag; }
    public void setAccessFlag(String accessFlag) { this.accessFlag = accessFlag; }
    public String getColumnId() { return columnId; }
    public void setColumnId(String columnId) { this.columnId = columnId; }
    public String getClassId() { return classId; }
    public void setClassId(String classId) { this.classId = classId; }
    public String getTopFlag() { return topFlag; }
    public void setTopFlag(String topFlag) { this.topFlag = topFlag; }
    public LocalDateTime getTopDate() { return topDate; }
    public void setTopDate(LocalDateTime topDate) { this.topDate = topDate; }
    public String getTopBy() { return topBy; }
    public void setTopBy(String topBy) { this.topBy = topBy; }
    public String getEliteFlag() { return eliteFlag; }
    public void setEliteFlag(String eliteFlag) { this.eliteFlag = eliteFlag; }
    public LocalDateTime getEliteDate() { return eliteDate; }
    public void setEliteDate(LocalDateTime eliteDate) { this.eliteDate = eliteDate; }
    public String getEliteBy() { return eliteBy; }
    public void setEliteBy(String eliteBy) { this.eliteBy = eliteBy; }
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
