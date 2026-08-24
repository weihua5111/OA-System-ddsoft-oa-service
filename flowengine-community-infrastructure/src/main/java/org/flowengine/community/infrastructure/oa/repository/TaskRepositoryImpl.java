package org.flowengine.community.infrastructure.oa.repository;

import lombok.RequiredArgsConstructor;
import org.flowengine.community.domain.repository.oa.TaskRepository;
import org.flowengine.community.domain.model.oa.task.TaskAggregate;
import org.flowengine.community.infrastructure.oa.mapper.OaTaskMapper;
import org.flowengine.community.infrastructure.oa.persistence.OaTaskPO;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 任务仓储实现
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Repository("communityTaskRepository")
@RequiredArgsConstructor
public class TaskRepositoryImpl implements TaskRepository {

    private final OaTaskMapper taskMapper;

    @Override
    public Optional<TaskAggregate> findById(String id) {
        OaTaskPO po = taskMapper.selectTaskDetailById(id);
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public List<TaskAggregate> findList(String keyword, Integer status, Integer priority,
                                         String joinType, List<String> searchUsers,
                                         String nodeId, String projectId, String userId,
                                         int pageNo, int pageSize) {
        return taskMapper.selectTaskPage(
                new com.baomidou.mybatisplus.extension.plugins.pagination.Page(pageNo, pageSize),
                keyword, status, priority, joinType, searchUsers, nodeId, projectId, userId)
            .getRecords()
            .stream().map(this::toDomain)
            .collect(Collectors.toList());
    }

    @Override
    public TaskAggregate save(TaskAggregate task) {
        OaTaskPO po = toPO(task);
        if (task.getId() == null) {
            taskMapper.insert(po);
        } else {
            taskMapper.updateById(po);
        }
        return toDomain(po);
    }

    @Override
    public void deleteById(String id) {
        taskMapper.deleteTaskByLogic(id);
    }

    @Override
    public void updateStatus(String id, Integer status) {
        taskMapper.updateTaskStatus(id, status);
    }

    @Override
    public String generateSerialNo() {
        return taskMapper.selectTaskSerialNo();
    }

    private TaskAggregate toDomain(OaTaskPO po) {
        if (po == null) return null;
        TaskAggregate task = new TaskAggregate();
        if (po.getId() != null) {
            task.setId(String.valueOf(po.getId()));
        }
        task.setTaskName(po.getTaskName());
        task.setTaskNo(po.getTaskNo());
        task.setProjectId(po.getProjectId());
        task.setStageId(po.getStageId());
        task.setParentId(po.getParentId());
        task.setPriority(po.getPriority());
        task.setStatus(po.getStatus());
        task.setReadFlag(po.getReadFlag());
        task.setProgress(po.getProgress());
        task.setExecutorId(po.getExecutorId());
        task.setExecutorName(po.getExecutorName());
        task.setPlanBeginDate(po.getPlanBeginDate());
        task.setPlanEndDate(po.getPlanEndDate());
        task.setActualBeginDate(po.getActualBeginDate());
        task.setActualEndDate(po.getActualEndDate());
        task.setEstimateHours(po.getEstimateHours());
        task.setActualHours(po.getActualHours());
        task.setDescription(po.getDescription());
        task.setSort(po.getSort());
        task.setFinishDate(po.getFinishDate());
        task.setFinishUser(po.getFinishUser());
        task.setCreateBy(po.getCreateBy());
        task.setCreateTime(po.getCreateTime());
        task.setUpdateBy(po.getUpdateBy());
        task.setUpdateTime(po.getUpdateTime());
        task.setDelFlag(po.getDelFlag());
        return task;
    }

    private OaTaskPO toPO(TaskAggregate task) {
        OaTaskPO po = new OaTaskPO();
        if (task.getId() != null) {
            po.setId(Long.parseLong(task.getId()));
        }
        po.setTaskName(task.getTaskName());
        po.setTaskNo(task.getTaskNo());
        po.setProjectId(task.getProjectId());
        po.setStageId(task.getStageId());
        po.setParentId(task.getParentId());
        po.setPriority(task.getPriority());
        po.setStatus(task.getStatus());
        po.setReadFlag(task.getReadFlag());
        po.setProgress(task.getProgress());
        po.setExecutorId(task.getExecutorId());
        po.setExecutorName(task.getExecutorName());
        po.setPlanBeginDate(task.getPlanBeginDate());
        po.setPlanEndDate(task.getPlanEndDate());
        po.setActualBeginDate(task.getActualBeginDate());
        po.setActualEndDate(task.getActualEndDate());
        po.setEstimateHours(task.getEstimateHours());
        po.setActualHours(task.getActualHours());
        po.setDescription(task.getDescription());
        po.setSort(task.getSort());
        po.setFinishDate(task.getFinishDate());
        po.setFinishUser(task.getFinishUser());
        po.setCreateBy(task.getCreateBy());
        po.setCreateTime(task.getCreateTime());
        po.setUpdateBy(task.getUpdateBy());
        po.setUpdateTime(task.getUpdateTime());
        po.setDelFlag(task.getDelFlag());
        return po;
    }
}
