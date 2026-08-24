package org.flowengine.oaproject.task.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * OA任务评论持久化实体
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@TableName("oa_task_comment")
public class OaTaskCommentPO implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableField(fill = FieldFill.INSERT)
    private Long createBy;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Long updateBy;
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    private Long id;
    private Long taskId;
    private String taskTitle;
    private String commentType;
    private String comment;
    private Long userId;
    private String userName;
    private String userPhoto;
    private Long parentId;
    private Long replyUserId;
    private String replyUserName;
    private String delFlag;
    private Long tenantId;
}
