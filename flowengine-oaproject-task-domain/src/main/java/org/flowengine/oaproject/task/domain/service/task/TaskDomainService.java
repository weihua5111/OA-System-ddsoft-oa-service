package org.flowengine.oaproject.task.domain.service.task;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.oaproject.task.domain.model.task.OaTask;
import org.flowengine.oaproject.task.domain.repository.task.TaskRepository;

import java.util.List;

/**
 * 任务领域服务
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@RequiredArgsConstructor
public class TaskDomainService {

    private final TaskRepository taskRepository;

    /**
     * 批量完成任务（状态满验证）
     */
    public int completeAllAssigned(Long userId) {
        List<OaTask> tasks = taskRepository.findByAssigneeUserId(userId);
        int count = 0;
        for (OaTask task : tasks) {
            if (task.getStatus() != null && task.getStatus() == 2) {
                task.complete();
                taskRepository.save(task);
                count++;
            }
        }
        log.info("用户 {} 批量完成任务数量 {}", userId, count);
        return count;
    }

    /**
     * 获取逾期任务
     */
    public List<OaTask> getOverdueTasks() {
        return taskRepository.findExpiringSoon(0);
    }

    /**
     * 业务不变验证块：紧急任务必须设置截止日期
     */
    public void createTask(OaTask task) {
        if (task.getPriority() != null && task.getPriority() == 4 && task.getDueDate() == null) {
            task.setDueDate(java.time.LocalDateTime.now().plusDays(3));
        }
        taskRepository.save(task);
        log.info("任务创建成功: id={}, title={}", task.getId(), task.getTaskTitle());
    }
}
