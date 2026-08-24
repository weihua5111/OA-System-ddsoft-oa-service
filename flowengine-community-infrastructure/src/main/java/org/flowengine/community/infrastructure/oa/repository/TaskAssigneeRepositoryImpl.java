package org.flowengine.community.infrastructure.oa.repository;

import lombok.RequiredArgsConstructor;
import org.flowengine.community.domain.repository.oa.TaskAssigneeRepository;
import org.flowengine.community.domain.model.oa.task.TaskAssignee;
import org.flowengine.community.infrastructure.oa.mapper.OaTaskTeamWorkerMapper;
import org.flowengine.community.infrastructure.oa.persistence.OaTaskTeamWorkerPO;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 任务分配仓储实现
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Repository
@RequiredArgsConstructor
public class TaskAssigneeRepositoryImpl implements TaskAssigneeRepository {

    private final OaTaskTeamWorkerMapper teamWorkerMapper;

    @Override
    public Optional<TaskAssignee> findById(String id) {
        OaTaskTeamWorkerPO po = teamWorkerMapper.selectById(id);
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public List<TaskAssignee> findByTaskId(String taskId) {
        return teamWorkerMapper.selectTaskWorkers(taskId)
            .stream().map(this::toDomain)
            .toList();
    }

    @Override
    public List<TaskAssignee> findByUserId(String userId) {
        return List.of();
    }

    @Override
    public List<String> findTaskIdsByUserId(String userId, String workerType) {
        return teamWorkerMapper.selectUserTasks(userId, workerType);
    }

    @Override
    public Optional<TaskAssignee> findByTaskAndUser(String taskId, String userId) {
        var wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<OaTaskTeamWorkerPO>()
            .eq(OaTaskTeamWorkerPO::getTaskId, taskId)
            .eq(OaTaskTeamWorkerPO::getUserId, userId);
        OaTaskTeamWorkerPO po = teamWorkerMapper.selectOne(wrapper);
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public TaskAssignee save(TaskAssignee assignee) {
        OaTaskTeamWorkerPO po = toPO(assignee);
        if (assignee.getId() == null) {
            teamWorkerMapper.insert(po);
        } else {
            teamWorkerMapper.updateById(po);
        }
        return toDomain(po);
    }

    @Override
    public void deleteById(String id) {
        teamWorkerMapper.deleteById(id);
    }

    @Override
    public int deleteAllByTaskId(String taskId) {
        return teamWorkerMapper.deleteAllWorkers(taskId);
    }

    @Override
    public int deleteByTaskAndUser(String taskId, String userId) {
        return teamWorkerMapper.deleteByTaskAndUser(taskId, userId);
    }

    @Override
    public int batchInsert(List<TaskAssignee> assignees) {
        List<OaTaskTeamWorkerPO> pos = assignees.stream().map(this::toPO).toList();
        return teamWorkerMapper.batchInsertWorkers(pos);
    }

    @Override
    public int countByTaskAndUser(String taskId, String userId) {
        return teamWorkerMapper.countByTaskAndUser(taskId, userId);
    }

    private TaskAssignee toDomain(OaTaskTeamWorkerPO po) {
        if (po == null) return null;
        TaskAssignee assignee = new TaskAssignee();
        if (po.getId() != null) {
            assignee.setId(Long.valueOf(po.getId()));
        }
        if (po.getTaskId() != null) {
            assignee.setTaskId(Long.valueOf(po.getTaskId()));
        }
        if (po.getUserId() != null) {
            assignee.setUserId(Long.valueOf(po.getUserId()));
        }
        assignee.setUserName(po.getUserName());
        assignee.setUserPhoto(po.getUserPhoto());
        if (po.getDeptId() != null) {
            assignee.setDeptId(Long.valueOf(po.getDeptId()));
        }
        assignee.setDeptName(po.getDeptName());
        assignee.setWorkerType(po.getWorkerType());
        assignee.setRole(po.getRole());
        assignee.setSort(po.getSort());
        assignee.setCreateBy(po.getCreateBy());
        assignee.setCreateTime(po.getCreateTime());
        assignee.setUpdateBy(po.getUpdateBy());
        assignee.setUpdateTime(po.getUpdateTime());
        return assignee;
    }

    private OaTaskTeamWorkerPO toPO(TaskAssignee assignee) {
        if (assignee == null) return null;
        OaTaskTeamWorkerPO po = new OaTaskTeamWorkerPO();
        if (assignee.getId() != null) {
            po.setId(assignee.getId());
        }
        if (assignee.getTaskId() != null) {
            po.setTaskId(String.valueOf(assignee.getTaskId()));
        }
        if (assignee.getUserId() != null) {
            po.setUserId(String.valueOf(assignee.getUserId()));
        }
        po.setUserName(assignee.getUserName());
        po.setUserPhoto(assignee.getUserPhoto());
        if (assignee.getDeptId() != null) {
            po.setDeptId(String.valueOf(assignee.getDeptId()));
        }
        po.setDeptName(assignee.getDeptName());
        po.setWorkerType(assignee.getWorkerType());
        po.setRole(assignee.getRole());
        po.setSort(assignee.getSort());
        po.setCreateBy(assignee.getCreateBy());
        po.setCreateTime(assignee.getCreateTime());
        po.setUpdateBy(assignee.getUpdateBy());
        po.setUpdateTime(assignee.getUpdateTime());
        return po;
    }
}