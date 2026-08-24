package org.flowengine.community.domain.model.oa.task;

import java.time.LocalDateTime;

/**
 * 任务评论聚合根
 *
 * @author 陈伟华
 * @since JDK 25
 */
public class TaskComment {

    private Long id;
    private Long taskId;
    private Long parentId;
    private Long userId;
    private String userName;
    private String userPhoto;
    private String content;
    private String atUsers;
    private Integer likeNum;
    private String taskTitle;
    private String commentType;
    private String comment;
    private String memo;
    private Long replyerId;
    private String replyerName;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;

    public TaskComment() {
    }

    public TaskComment(Long id) {
        this.id = id;
    }

    public static TaskComment create(Long taskId, Long userId, String userName, String content) {
        TaskComment comment = new TaskComment();
        comment.taskId = taskId;
        comment.userId = userId;
        comment.userName = userName;
        comment.content = content;
        comment.likeNum = 0;
        return comment;
    }

    public void reply(Long replyerId, String replyerName, String content) {
        TaskComment reply = new TaskComment();
        reply.taskId = this.taskId;
        reply.parentId = this.id;
        reply.userId = replyerId;
        reply.userName = replyerName;
        reply.content = content;
        reply.likeNum = 0;
    }

    public void like() {
        this.likeNum++;
    }

    public void unlike() {
        if (this.likeNum > 0) {
            this.likeNum--;
        }
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTaskId() { return taskId; }
    public void setTaskId(Long taskId) { this.taskId = taskId; }
    public Long getParentId() { return parentId; }
    public void setParentId(Long parentId) { this.parentId = parentId; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getUserName() { return userName; }
    public void setUserName(String userName) { this.userName = userName; }
    public String getUserPhoto() { return userPhoto; }
    public void setUserPhoto(String userPhoto) { this.userPhoto = userPhoto; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public String getAtUsers() { return atUsers; }
    public void setAtUsers(String atUsers) { this.atUsers = atUsers; }
    public Integer getLikeNum() { return likeNum; }
    public void setLikeNum(Integer likeNum) { this.likeNum = likeNum; }
    public String getTaskTitle() { return taskTitle; }
    public void setTaskTitle(String taskTitle) { this.taskTitle = taskTitle; }
    public String getCommentType() { return commentType; }
    public void setCommentType(String commentType) { this.commentType = commentType; }
    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }
    public String getMemo() { return memo; }
    public void setMemo(String memo) { this.memo = memo; }
    public Long getReplyerId() { return replyerId; }
    public void setReplyerId(Long replyerId) { this.replyerId = replyerId; }
    public String getReplyerName() { return replyerName; }
    public void setReplyerName(String replyerName) { this.replyerName = replyerName; }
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
