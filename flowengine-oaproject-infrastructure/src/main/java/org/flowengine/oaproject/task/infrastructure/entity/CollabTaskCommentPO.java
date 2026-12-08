package org.flowengine.oaproject.task.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import org.flowengine.oaproject.task.domain.model.CollabTaskComment;

/**
 * 任务评论持久化实体（collab_task_comment）。
 *
 * <p>type：1普通评论 2总结评论 3完成评论；scope：inner 内部可见 / outer 外部可见；
 * atUsers 存 @提及用户ID的 JSON 数组字符串；likeCount 点赞数。
 *
 */
@Data
@TableName("collab_task_comment")
public class CollabTaskCommentPO implements CollabTaskComment, Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long taskId;

    /** 楼中楼父评论ID */
    private Long parentId;

    /** 评论类型 1普通 2总结 3完成 */
    private String type;

    /** 可见范围 inner内部 / outer外部 */
    private String scope;

    private String content;

    /** @提及用户ID(JSON数组) */
    private String atUsers;

    private Integer likeCount;

    private Long userId;

    private String userName;

    private String userPhoto;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;

    @TableLogic
    private Integer delFlag;
}