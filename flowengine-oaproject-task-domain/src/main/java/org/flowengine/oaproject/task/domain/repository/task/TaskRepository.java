package org.flowengine.oaproject.task.domain.repository.task;

import org.flowengine.domain.Repository;
import org.flowengine.oaproject.task.domain.model.task.OaTask;

import java.util.List;

/**
 * 任务仓储接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface TaskRepository extends Repository<OaTask, Long> {

    /**
     * 根据项目ID查询任务列表
     */
    List<OaTask> findByProjectId(Long projectId);

    /**
     * 根据负责人查询任务列表
     */
    List<OaTask> findByAssigneeUserId(Long userId);

    /**
     * 根据负责人ID查找子任务
     */
    List<OaTask> findByParentTaskId(Long parentTaskId);

    /**
     * 查询用户创建的所有任务
     */
    List<OaTask> findByCreateBy(Long userId);

    /**
     * 查询即将逾期的任务（截止交付日期在指定天数内）
     */
    List<OaTask> findExpiringSoon(int days);
}
