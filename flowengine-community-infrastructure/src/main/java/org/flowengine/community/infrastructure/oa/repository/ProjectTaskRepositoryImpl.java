package org.flowengine.community.infrastructure.oa.repository;

import lombok.RequiredArgsConstructor;
import org.flowengine.community.domain.repository.oa.ProjectTaskRepository;
import org.flowengine.community.domain.model.oa.project.aggregate.ProjectTask;
import org.flowengine.community.infrastructure.oa.mapper.FeOaProjectTaskMapper;
import org.flowengine.community.infrastructure.oa.persistence.FeOaProjectTaskPO;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 项目任务仓储实现
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Repository
@RequiredArgsConstructor
public class ProjectTaskRepositoryImpl implements ProjectTaskRepository {

    private final FeOaProjectTaskMapper taskMapper;

    @Override
    public Optional<ProjectTask> findById(String id) {
        FeOaProjectTaskPO po = taskMapper.selectTaskDetailById(id);
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public List<ProjectTask> findByProjectId(String projectId) {
        return taskMapper.selectByProjectId(projectId)
            .stream().map(this::toDomain)
            .collect(Collectors.toList());
    }

    @Override
    public List<ProjectTask> findByMilestoneId(String milestoneId) {
        return taskMapper.selectByMilestoneId(milestoneId)
            .stream().map(this::toDomain)
            .collect(Collectors.toList());
    }

    @Override
    public List<ProjectTask> findTodoByUserId(String userId, int limit) {
        return taskMapper.selectTodoByUserId(userId, limit)
            .stream().map(this::toDomain)
            .collect(Collectors.toList());
    }

    @Override
    public List<ProjectTask> findByKeywordAndFilters(String projectId, String milestoneId, String keyword,
                                                      String status, String assigneeId) {
        var page = new com.baomidou.mybatisplus.extension.plugins.pagination.Page(1, 1000);
        return taskMapper.selectTaskPage(page, projectId, milestoneId, keyword, status, assigneeId)
            .getRecords()
            .stream().map(this::toDomain)
            .collect(Collectors.toList());
    }

    @Override
    public ProjectTask save(ProjectTask task) {
        FeOaProjectTaskPO po = toPO(task);
        if (task.getId() == null) {
            taskMapper.insert(po);
        } else {
            taskMapper.updateById(po);
        }
        return toDomain(po);
    }

    @Override
    public void deleteById(String id) {
        taskMapper.deleteById(id);
    }

    @Override
    public int deleteByProjectId(String projectId) {
        return taskMapper.deleteByProjectId(projectId);
    }

    @Override
    public long countByProjectId(String projectId) {
        return taskMapper.countByProjectId(projectId);
    }

    @Override
    public long countByMilestoneId(String milestoneId) {
        return taskMapper.countByMilestoneId(milestoneId);
    }

    @Override
    public long countCompletedByProjectId(String projectId) {
        return taskMapper.countCompletedByProjectId(projectId);
    }

    @Override
    public int updateStatus(String id, String status, String updateBy) {
        return taskMapper.updateTaskStatus(id, status, updateBy);
    }

    @Override
    public int updateProgress(String id, Integer progress, String updateBy) {
        return taskMapper.updateTaskProgress(id, progress, updateBy);
    }

    @Override
    public int assignTask(String id, String assigneeId, String assigneeName, String updateBy) {
        return taskMapper.assignTask(id, assigneeId, assigneeName, null, updateBy);
    }

    private ProjectTask toDomain(FeOaProjectTaskPO po) {
        ProjectTask task = new ProjectTask();
        task.setId(Long.valueOf(po.getId()));
        task.setProjectId(po.getProjectId() != null ? Long.valueOf(po.getProjectId()) : null);
        task.setMilestoneId(po.getMilestoneId() != null ? Long.valueOf(po.getMilestoneId()) : null);
        task.setTaskNo(po.getTaskNo());
        task.setName(po.getName());
        task.setTaskTitle(po.getTaskTitle());
        task.setDescription(po.getDescription());
        task.setStatus(po.getStatus());
        task.setPriority(po.getPriority());
        task.setBeginDate(po.getBeginDate());
        task.setEndDate(po.getEndDate());
        task.setActualBeginDate(po.getActualBeginDate());
        task.setActualEndDate(po.getActualEndDate());
        task.setEstimatedTime(po.getEstimatedTime());
        task.setActualTime(po.getActualTime());
        task.setProgress(po.getProgress());
        task.setAssigneeId(po.getAssigneeId() != null ? Long.valueOf(po.getAssigneeId()) : null);
        task.setAssigneeName(po.getAssigneeName());
        task.setAssigneeImage(po.getAssigneeImage());
        task.setParentId(po.getParentId() != null ? Long.valueOf(po.getParentId()) : null);
        task.setLevel(po.getLevel());
        task.setChildTaskFlag("1".equals(po.getChildTaskFlag()));
        task.setCommentFlag("1".equals(po.getCommentFlag()));
        task.setAttachmentFlag("1".equals(po.getAttachmentFlag()));
        task.setSubtaskCount(po.getSubtaskCount());
        task.setCompletedSubtaskCount(po.getCompletedSubtaskCount());
        task.setSort(po.getSort());
        task.setStageId(po.getStageId() != null ? Long.valueOf(po.getStageId()) : null);
        task.setStageName(po.getStageName());
        task.setCreateBy(po.getCreateBy());
        task.setCreateTime(po.getCreateTime());
        task.setUpdateBy(po.getUpdateBy());
        task.setUpdateTime(po.getUpdateTime());
        return task;
    }

    private FeOaProjectTaskPO toPO(ProjectTask task) {
        FeOaProjectTaskPO po = new FeOaProjectTaskPO();
        if (task.getId() != null) {
            po.setId(String.valueOf(task.getId()));
        }
        if (task.getProjectId() != null) {
            po.setProjectId(String.valueOf(task.getProjectId()));
        }
        if (task.getMilestoneId() != null) {
            po.setMilestoneId(String.valueOf(task.getMilestoneId()));
        }
        po.setTaskNo(task.getTaskNo());
        po.setName(task.getName());
        po.setTaskTitle(task.getTaskTitle());
        po.setDescription(task.getDescription());
        po.setStatus(task.getStatus());
        po.setPriority(task.getPriority());
        po.setBeginDate(task.getBeginDate());
        po.setEndDate(task.getEndDate());
        po.setActualBeginDate(task.getActualBeginDate());
        po.setActualEndDate(task.getActualEndDate());
        po.setEstimatedTime(task.getEstimatedTime());
        po.setActualTime(task.getActualTime());
        po.setProgress(task.getProgress());
        if (task.getAssigneeId() != null) {
            po.setAssigneeId(String.valueOf(task.getAssigneeId()));
        }
        po.setAssigneeName(task.getAssigneeName());
        po.setAssigneeImage(task.getAssigneeImage());
        if (task.getParentId() != null) {
            po.setParentId(String.valueOf(task.getParentId()));
        }
        po.setLevel(task.getLevel());
        po.setChildTaskFlag(task.getChildTaskFlag() != null && task.getChildTaskFlag() ? "1" : "0");
        po.setCommentFlag(task.getCommentFlag() != null && task.getCommentFlag() ? "1" : "0");
        po.setAttachmentFlag(task.getAttachmentFlag() != null && task.getAttachmentFlag() ? "1" : "0");
        po.setSubtaskCount(task.getSubtaskCount());
        po.setCompletedSubtaskCount(task.getCompletedSubtaskCount());
        po.setSort(task.getSort());
        if (task.getStageId() != null) {
            po.setStageId(String.valueOf(task.getStageId()));
        }
        po.setStageName(task.getStageName());
        po.setCreateBy(task.getCreateBy());
        po.setCreateTime(task.getCreateTime());
        po.setUpdateBy(task.getUpdateBy());
        po.setUpdateTime(task.getUpdateTime());
        return po;
    }
}
