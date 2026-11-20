package org.flowengine.workflow.infrastructure.workflow.repository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.domain.model.task.TaskQuery;
import org.flowengine.workflow.domain.repository.TaskRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.TaskMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.TaskPO;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 任务仓储实现
 *
 * <p>20261116-chenweihua：显式 bean 名。本类与 {@code org.flowengine.oaproject.task.infrastructure.ct.
 * repository.TaskRepositoryImpl} 的默认 bean 名（taskRepositoryImpl）相同，两者都在
 * {@code org.flowengine} 扫描范围内，Spring 组件扫描会抛 ConflictingBeanDefinitionException
 * 导致应用起不来。全仓没有任何按名注入 "taskRepositoryImpl" 的引用（注入都按 TaskRepository 类型），
 * 所以这里只改名、不动实现。
 */
@Slf4j
@Repository("flowengineWorkflowTaskRepository")
@RequiredArgsConstructor
public class TaskRepositoryImpl implements TaskRepository {

    private final TaskMapper taskMapper;

    @Override
    public Optional<TaskQuery> findById(String taskId) {
        TaskPO po = taskMapper.selectByTaskId(taskId);
        return Optional.ofNullable(convertToModel(po));
    }

    @Override
    public List<TaskQuery> findByAssignee(String assignee) {
        List<TaskPO> list = taskMapper.selectByAssignee(assignee);
        return list.stream().map(this::convertToModel).toList();
    }

    @Override
    public List<TaskQuery> findByAssigneeAndParams(String assignee, Map<String, Object> params) {
        return findByAssignee(assignee);
    }

    @Override
    public List<TaskQuery> findByCandidateUser(String candidateUser) {
        List<TaskPO> list = taskMapper.selectByCandidateUser(candidateUser);
        return list.stream().map(this::convertToModel).toList();
    }

    @Override
    public List<TaskQuery> findByProcessInstanceId(String processInstanceId) {
        List<TaskPO> list = taskMapper.selectByProcessInstanceId(processInstanceId);
        return list.stream().map(this::convertToModel).toList();
    }

    @Override
    public List<TaskQuery> findByProcessDefinitionKey(String processDefinitionKey) {
        List<TaskPO> list = taskMapper.selectByDefinitionKey(processDefinitionKey);
        return list.stream().map(this::convertToModel).toList();
    }

    @Override
    public void update(TaskQuery task) {
    }

    @Override
    public void delete(String taskId) {
    }

    private TaskQuery convertToModel(TaskPO po) {
        if (po == null) return null;
        return TaskQuery.builder()
                .taskId(po.getTaskId())
                .name(po.getName())
                .description(po.getDescription())
                .processInstanceId(po.getProcessInstanceId())
                .processDefinitionKey(po.getDefinitionKey())
                .executionId(po.getExecutionId())
                .assignee(po.getAssignee())
                .owner(po.getOwner())
                .candidateUser(po.getCandidateUser())
                .candidateGroup(po.getCandidateGroup())
                .priority(po.getPriority())
                .category(po.getCategory())
                .createTime(po.getCreateTime())
                .dueDate(po.getDueDate())
                .claimTime(po.getClaimTime())
                .suspensionState(po.getSuspensionState())
                .tenantId(po.getTenantId())
                .build();
    }
}
