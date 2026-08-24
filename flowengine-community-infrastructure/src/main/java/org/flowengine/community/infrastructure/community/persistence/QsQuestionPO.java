package org.flowengine.community.infrastructure.community.persistence;

import com.baomidou.mybatisplus.annotation.*;

import java.time.LocalDateTime;

/**
 * 问答问题 PO - 对应表 qs_question
 *
 * <p>字段已与 PostgreSQL 真实 schema 对齐（2026-07-05 inspect + patch 结果）。
 */
@TableName("qs_question")
public class QsQuestionPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 提问人ID（应用层保持 String 类型，对应 sys_user.user_id VARCHAR(64)） */
    private String userId;

    /** 提问人姓名（冗余存储，避免列表查询关联 sys_user） */
    private String userName;

    /** 问题标题 */
    private String title;

    /** 问题正文（真实表列名是 comment，不是 content） */
    private String comment;

    /** 标签 */
    private String tag;

    /** 可见范围：1所有人 2指定人 3创建人 */
    private String accessFlag;

    /** 栏目ID */
    private String columnId;

    /** 分类ID */
    private String classId;

    /** 置顶标志 */
    private String topFlag;

    /** 置顶时间 */
    private LocalDateTime topDate;

    /** 置顶人 */
    private String topBy;

    /** 加精标志 */
    private String eliteFlag;

    /** 加精时间 */
    private LocalDateTime eliteDate;

    /** 加精人 */
    private String eliteBy;

    /** 悬赏积分，0 表示无悬赏 */
    private Integer rewardPoints;

    /** 点赞数 */
    private Integer likeCount;

    /** 浏览数 */
    private Integer viewCount;

    /** 回答数 */
    private Integer answerCount;

    /** 被采纳的回答ID */
    private Long acceptedAnswerId;

    /** 状态：0=待审核 1=已发布 2=已下架 */
    private String status;

    /** 审核标志：0=未审核 1=通过 2=拒绝 */
    private String auditFlag;

    /** 审核人 */
    private String auditBy;

    /** 审核时间 */
    private LocalDateTime auditTime;

    /** 审核备注 */
    private String auditRemark;

    /** 创建人（用户名） */
    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新人 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 删除标志 */
    @TableLogic
    private String delFlag;

    /** 租户编码 */
    private String tenantCode;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public String getUserName() { return userName; }
    public void setUserName(String userName) { this.userName = userName; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }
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
    public Integer getRewardPoints() { return rewardPoints; }
    public void setRewardPoints(Integer rewardPoints) { this.rewardPoints = rewardPoints; }
    public Integer getLikeCount() { return likeCount; }
    public void setLikeCount(Integer likeCount) { this.likeCount = likeCount; }
    public Integer getViewCount() { return viewCount; }
    public void setViewCount(Integer viewCount) { this.viewCount = viewCount; }
    public Integer getAnswerCount() { return answerCount; }
    public void setAnswerCount(Integer answerCount) { this.answerCount = answerCount; }
    public Long getAcceptedAnswerId() { return acceptedAnswerId; }
    public void setAcceptedAnswerId(Long acceptedAnswerId) { this.acceptedAnswerId = acceptedAnswerId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getAuditFlag() { return auditFlag; }
    public void setAuditFlag(String auditFlag) { this.auditFlag = auditFlag; }
    public String getAuditBy() { return auditBy; }
    public void setAuditBy(String auditBy) { this.auditBy = auditBy; }
    public LocalDateTime getAuditTime() { return auditTime; }
    public void setAuditTime(LocalDateTime auditTime) { this.auditTime = auditTime; }
    public String getAuditRemark() { return auditRemark; }
    public void setAuditRemark(String auditRemark) { this.auditRemark = auditRemark; }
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