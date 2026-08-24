package org.flowengine.community.infrastructure.oa.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.time.LocalDateTime;

/**
 * OA任务评论PO
 */
@Data
@TableName("fe_oa_task_comment")
public class OaTaskCommentPO {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

    @TableField("task_id")
    private String taskId;

    @TableField("parent_id")
    private String parentId;

    @TableField("user_id")
    private String userId;

    @TableField("user_name")
    private String userName;

    @TableField("user_photo")
    private String userPhoto;

    @TableField("content")
    private String content;

    @TableField("at_users")
    private String atUsers;

    @TableField("like_num")
    private Integer likeNum;

    @TableField("task_title")
    private String taskTitle;

    @TableField("comment_type")
    private String commentType;

    @TableField("comment")
    private String comment;

    @TableField("memo")
    private String memo;

    @TableField("replyer_id")
    private String replyerId;

    @TableField("replyer_name")
    private String replyerName;

    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;

    // Controller 别名方法
    private String atUserIds;
    private String atUserNames;
    private String attachments;

    public String getAtUserIds() { return atUserIds; }
    public void setAtUserIds(String atUserIds) { this.atUserIds = atUserIds; }
    public String getAtUserNames() { return atUserNames; }
    public void setAtUserNames(String atUserNames) { this.atUserNames = atUserNames; }
    public String getAttachments() { return attachments; }
    public void setAttachments(String attachments) { this.attachments = attachments; }
}
