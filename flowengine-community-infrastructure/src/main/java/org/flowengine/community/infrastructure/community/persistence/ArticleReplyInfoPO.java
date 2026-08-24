package org.flowengine.community.infrastructure.community.persistence;

import com.baomidou.mybatisplus.annotation.*;
import java.io.Serial;
import java.time.LocalDateTime;

/**
 * 文章评论PO - 对应表 article_reply_info
 */
@TableName("article_reply_info")
public class ArticleReplyInfoPO {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 文章ID */
    private String articleId;

    /** 回复ID（顶级为空，回复时存储被回复的评论ID） */
    private String replyId;

    /** 用户ID */
    private String userId;

    /** 用户名 */
    private String userName;

    /** 用户头像 */
    private String userPhoto;

    /** 置顶标志 */
    private String topFlag;

    /** 置顶时间 */
    private LocalDateTime topDate;

    /** 加精标志 */
    private String eliteFlag;

    /** 加精时间 */
    private LocalDateTime eliteDate;

    /** 审核状态：0-待审批 1-审批通过 2-审批退回 */
    private String auditStatus;

    /** 审核时间 */
    private LocalDateTime auditDate;

    /** 审核人ID */
    private String auditUserId;

    /** 创建人 */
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

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getArticleId() {
        return articleId;
    }

    public void setArticleId(String articleId) {
        this.articleId = articleId;
    }

    public String getReplyId() {
        return replyId;
    }

    public void setReplyId(String replyId) {
        this.replyId = replyId;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getUserName() {
        return userName;
    }

    public void setUserName(String userName) {
        this.userName = userName;
    }

    public String getUserPhoto() {
        return userPhoto;
    }

    public void setUserPhoto(String userPhoto) {
        this.userPhoto = userPhoto;
    }

    public String getTopFlag() {
        return topFlag;
    }

    public void setTopFlag(String topFlag) {
        this.topFlag = topFlag;
    }

    public LocalDateTime getTopDate() {
        return topDate;
    }

    public void setTopDate(LocalDateTime topDate) {
        this.topDate = topDate;
    }

    public String getEliteFlag() {
        return eliteFlag;
    }

    public void setEliteFlag(String eliteFlag) {
        this.eliteFlag = eliteFlag;
    }

    public LocalDateTime getEliteDate() {
        return eliteDate;
    }

    public void setEliteDate(LocalDateTime eliteDate) {
        this.eliteDate = eliteDate;
    }

    public String getAuditStatus() {
        return auditStatus;
    }

    public void setAuditStatus(String auditStatus) {
        this.auditStatus = auditStatus;
    }

    public LocalDateTime getAuditDate() {
        return auditDate;
    }

    public void setAuditDate(LocalDateTime auditDate) {
        this.auditDate = auditDate;
    }

    public String getAuditUserId() {
        return auditUserId;
    }

    public void setAuditUserId(String auditUserId) {
        this.auditUserId = auditUserId;
    }

    public String getCreateBy() {
        return createBy;
    }

    public void setCreateBy(String createBy) {
        this.createBy = createBy;
    }

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }

    public String getUpdateBy() {
        return updateBy;
    }

    public void setUpdateBy(String updateBy) {
        this.updateBy = updateBy;
    }

    public LocalDateTime getUpdateTime() {
        return updateTime;
    }

    public void setUpdateTime(LocalDateTime updateTime) {
        this.updateTime = updateTime;
    }

    public String getDelFlag() {
        return delFlag;
    }

    public void setDelFlag(String delFlag) {
        this.delFlag = delFlag;
    }
}
