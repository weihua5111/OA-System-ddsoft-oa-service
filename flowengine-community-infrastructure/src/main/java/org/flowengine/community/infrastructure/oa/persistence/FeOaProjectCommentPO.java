package org.flowengine.community.infrastructure.oa.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.time.LocalDateTime;

/**
 * OA项目评论PO
 */
@Data
@TableName("fe_oa_project_comment")
public class FeOaProjectCommentPO {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

    @TableField("project_id")
    private String projectId;

    @TableField("stage_id")
    private String stageId;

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

    @TableField("comment_type")
    private String commentType;

    @TableField("project_type")
    private String projectType;

    @TableField("at_users")
    private String atUsers;

    @TableField("like_count")
    private Integer likeCount;

    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
}
