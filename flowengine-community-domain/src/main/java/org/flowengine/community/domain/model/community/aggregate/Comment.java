package org.flowengine.community.domain.model.community.aggregate;

import org.flowengine.community.domain.model.community.value.CommentType;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * 评论聚合根
 * <p>
 * 评论是社区模块的聚合根，包含评论的完整业务逻辑。
 * </p>
 *
 * @author 陈伟华
 * @since JDK 25
 */
public class Comment {

    private Long id;
    private Long articleId;
    private Long replyId;
    private String userId;
    private String userName;
    private String userPhoto;
    private String content;
    private CommentType type;
    private String auditStatus;
    private String auditorId;
    private LocalDateTime auditTime;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;

    public Comment() {
    }

    public Comment(Long id) {
        this.id = Objects.requireNonNull(id, "评论ID不能为空");
    }

    public static Comment createTopLevel(Long articleId, String userId, String userName, String userPhoto) {
        Comment comment = new Comment();
        comment.articleId = articleId;
        comment.userId = userId;
        comment.userName = userName;
        comment.userPhoto = userPhoto;
        comment.type = CommentType.TOP_LEVEL;
        comment.auditStatus = "0";
        return comment;
    }

    public static Comment createReply(Long articleId, Long replyId, String userId, String userName, String userPhoto) {
        Comment comment = new Comment();
        comment.articleId = articleId;
        comment.replyId = replyId;
        comment.userId = userId;
        comment.userName = userName;
        comment.userPhoto = userPhoto;
        comment.type = CommentType.REPLY;
        comment.auditStatus = "0";
        return comment;
    }

    public void approve(String auditorId) {
        this.auditStatus = "1";
        this.auditorId = auditorId;
        this.auditTime = LocalDateTime.now();
    }

    public void reject(String auditorId) {
        this.auditStatus = "2";
        this.auditorId = auditorId;
        this.auditTime = LocalDateTime.now();
    }

    public boolean isApproved() {
        return "1".equals(this.auditStatus);
    }

    // Getters and Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getArticleId() { return articleId; }
    public void setArticleId(Long articleId) { this.articleId = articleId; }
    public Long getReplyId() { return replyId; }
    public void setReplyId(Long replyId) { this.replyId = replyId; }
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public String getUserName() { return userName; }
    public void setUserName(String userName) { this.userName = userName; }
    public String getUserPhoto() { return userPhoto; }
    public void setUserPhoto(String userPhoto) { this.userPhoto = userPhoto; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public CommentType getType() { return type; }
    public void setType(CommentType type) { this.type = type; }
    public String getAuditStatus() { return auditStatus; }
    public void setAuditStatus(String auditStatus) { this.auditStatus = auditStatus; }
    public String getAuditorId() { return auditorId; }
    public void setAuditorId(String auditorId) { this.auditorId = auditorId; }
    public LocalDateTime getAuditTime() { return auditTime; }
    public void setAuditTime(LocalDateTime auditTime) { this.auditTime = auditTime; }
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
