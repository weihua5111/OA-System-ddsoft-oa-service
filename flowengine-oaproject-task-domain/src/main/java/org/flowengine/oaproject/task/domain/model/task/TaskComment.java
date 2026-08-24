package org.flowengine.oaproject.task.domain.model.task;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.flowengine.domain.Entity;

import java.time.LocalDateTime;

/**
 * 任务评论（子实体）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class TaskComment extends Entity<TaskComment> {

    private Long id;

    private Long taskId;

    /** 评论内容 */
    private String content;

    /** 评论用户ID */
    private Long commentUserId;

    private Long createBy;
    private LocalDateTime createTime;

    /** 回复目标评论ID（用于嵌套评论） */
    private Long replyToId;

    @Override
    protected Class<TaskComment> getType() {
        return TaskComment.class;
    }
}
