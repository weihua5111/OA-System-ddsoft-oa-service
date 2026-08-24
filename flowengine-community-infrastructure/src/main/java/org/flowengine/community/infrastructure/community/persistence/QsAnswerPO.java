package org.flowengine.community.infrastructure.community.persistence;

import com.baomidou.mybatisplus.annotation.*;

import java.time.LocalDateTime;

/**
 * 问答回答 PO - 对应表 qs_answer
 *
 * <p>字段已与 PostgreSQL 真实 schema 对齐（2026-07-05 inspect + patch 结果）。
 */
@TableName("qs_answer")
public class QsAnswerPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 问题ID */
    private String questionId;

    /** 父回答ID：0=顶级回答 其他为回复的回答ID */
    private String parentId;

    /** 回答内容（真实表列名是 comment，不是 content） */
    private String comment;

    /** 答主用户ID（应用层保持 String 类型） */
    private String userId;

    /** 答主姓名（冗余存储） */
    private String userName;

    /** 点赞数 */
    private Integer likeCount;

    /** 是否被采纳：0=否 1=是 */
    private String isAccept;

    /** 采纳时间 */
    private LocalDateTime acceptTime;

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

    /** 置顶标志 */
    private String topFlag;

    /** 置顶时间 */
    private LocalDateTime topDate;

    /** 置顶人 */
    private String topBy;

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
    public String getQuestionId() { return questionId; }
    public void setQuestionId(String questionId) { this.questionId = questionId; }
    public String getParentId() { return parentId; }
    public void setParentId(String parentId) { this.parentId = parentId; }
    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public String getUserName() { return userName; }
    public void setUserName(String userName) { this.userName = userName; }
    public Integer getLikeCount() { return likeCount; }
    public void setLikeCount(Integer likeCount) { this.likeCount = likeCount; }
    public String getIsAccept() { return isAccept; }
    public void setIsAccept(String isAccept) { this.isAccept = isAccept; }
    public LocalDateTime getAcceptTime() { return acceptTime; }
    public void setAcceptTime(LocalDateTime acceptTime) { this.acceptTime = acceptTime; }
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
    public String getTopFlag() { return topFlag; }
    public void setTopFlag(String topFlag) { this.topFlag = topFlag; }
    public LocalDateTime getTopDate() { return topDate; }
    public void setTopDate(LocalDateTime topDate) { this.topDate = topDate; }
    public String getTopBy() { return topBy; }
    public void setTopBy(String topBy) { this.topBy = topBy; }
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