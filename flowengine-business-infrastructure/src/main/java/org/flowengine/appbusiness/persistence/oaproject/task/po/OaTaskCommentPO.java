package org.flowengine.appbusiness.persistence.oaproject.task.po;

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

    /** 创建者 */
    @TableField(fill = FieldFill.INSERT)
    private Long createBy;
    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
    /** 更新者 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Long updateBy;
    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 评论ID */
    private Long id;

    /** 任务ID */
    private Long taskId;

    /** 任务标题 */
    private String taskTitle;

    /** 评论类型: 1普通 2总结 3完成 */
    private String commentType;

    /** 评论内容 */
    private String comment;

    /** 备注 */
    private String memo;

    /** 评论用户ID */
    private Long userId;

    /** 评论用户名称 */
    private String userName;

    /** 评论用户头像 */
    private String userPhoto;

    /** 父评论ID(回复) */
    private Long parentId;

    /** 被回复用户ID */
    private Long replyerId;

    /** 被回复用户名称 */
    private String replyerName;

    /** 点赞数 */
    private Integer likeNum;

    /** 租户ID */
    private Long tenantId;

    /** 备注 */
    private String remark;

    /** 删除标志 */
    @TableLogic
    private String delFlag;
}
