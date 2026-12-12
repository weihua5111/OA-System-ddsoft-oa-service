package org.flowengine.crm.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * CRM 任务评论点赞持久化对象（fe_crm_task_comment_like）。
 * 唯一索引 (comment_id, user_id) 防重复点赞；取消点赞物理删除，故无 del_flag。
 */
@Data
@Accessors(chain = true)
@TableName(value = "fe_crm_task_comment_like", autoResultMap = true)
public class FeCrmTaskCommentLikePO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long commentId;

    private Long userId;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}