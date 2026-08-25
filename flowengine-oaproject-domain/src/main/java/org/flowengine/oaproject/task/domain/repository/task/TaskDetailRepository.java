package org.flowengine.oaproject.task.domain.repository.task;

import org.flowengine.oaproject.task.domain.model.task.TaskCheckItem;
import org.flowengine.oaproject.task.domain.model.task.TaskComment;
import org.flowengine.oaproject.task.domain.model.task.TaskReport;
import org.flowengine.oaproject.task.domain.model.task.TaskAttachment;

import java.util.List;

/**
 * 任务子实体类仓储接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface TaskDetailRepository {

    /**
     * 根据任务ID查询所有检查项
     */
    List<TaskCheckItem> findByTaskId(Long taskId);

    /**
     * 根据任务ID查询所有评论
     */
    List<TaskComment> findCommentsByTaskId(Long taskId);

    /**
     * 根据任务ID查询所有报表
     */
    List<TaskReport> findReportsByTaskId(Long taskId);

    /**
     * 根据任务ID查询所有附件
     */
    List<TaskAttachment> findAttachmentsByTaskId(Long taskId);
}
