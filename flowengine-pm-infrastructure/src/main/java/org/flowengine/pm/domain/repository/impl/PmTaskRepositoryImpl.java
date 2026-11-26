package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmTaskMapper;
import org.flowengine.pm.domain.model.entity.PmTask;
import org.flowengine.pm.domain.repository.PmTaskRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_task 仓储实现（20261127-chenweihua：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE） */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmTaskRepositoryImpl implements PmTaskRepository {

    private final PmTaskMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmTask selectById(Long id) {
        LambdaQueryWrapper<PmTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmTask::getId, id);
        wrapper.eq(PmTask::getDelFlag, NOT_DELETED);
        return mapper.selectOne(wrapper);
    }

    @Override
    public List<PmTask> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmTask::getId, ids);
        wrapper.eq(PmTask::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public List<PmTask> selectList(LambdaQueryWrapper<PmTask> wrapper) {
        wrapper.eq(PmTask::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public IPage<PmTask> selectPage(IPage<PmTask> page, LambdaQueryWrapper<PmTask> wrapper) {
        wrapper.eq(PmTask::getDelFlag, NOT_DELETED);
        return mapper.selectPage(page, wrapper);
    }

    @Override
    public long selectCount(LambdaQueryWrapper<PmTask> wrapper) {
        wrapper.eq(PmTask::getDelFlag, NOT_DELETED);
        return mapper.selectCount(wrapper);
    }

    @Override
    public int insert(PmTask entity) {
        return mapper.insert(entity);
    }

    @Override
    public int updateWithVersion(PmTask patch, Integer expectedVersion) {
        LambdaUpdateWrapper<PmTask> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmTask::getId, patch.getId());
        wrapper.eq(PmTask::getDelFlag, NOT_DELETED);
        if (expectedVersion != null) {
            wrapper.eq(PmTask::getVersion, expectedVersion);
        }
        wrapper
               .set(patch.getProjectId() != null, PmTask::getProjectId, patch.getProjectId())
               .set(patch.getTaskNo() != null, PmTask::getTaskNo, patch.getTaskNo())
               .set(patch.getTaskCode() != null, PmTask::getTaskCode, patch.getTaskCode())
               .set(patch.getTitle() != null, PmTask::getTitle, patch.getTitle())
               .set(patch.getItemType() != null, PmTask::getItemType, patch.getItemType())
               .set(patch.getParentId() != null, PmTask::getParentId, patch.getParentId())
               .set(patch.getPath() != null, PmTask::getPath, patch.getPath())
               .set(patch.getLevel() != null, PmTask::getLevel, patch.getLevel())
               .set(patch.getSortNo() != null, PmTask::getSortNo, patch.getSortNo())
               .set(patch.getRank() != null, PmTask::getRank, patch.getRank())
               .set(patch.getStatus() != null, PmTask::getStatus, patch.getStatus())
               .set(patch.getStatusCategory() != null, PmTask::getStatusCategory, patch.getStatusCategory())
               .set(patch.getPriority() != null, PmTask::getPriority, patch.getPriority())
               .set(patch.getAssigneeId() != null, PmTask::getAssigneeId, patch.getAssigneeId())
               .set(patch.getAssigneeName() != null, PmTask::getAssigneeName, patch.getAssigneeName())
               .set(patch.getCreatorId() != null, PmTask::getCreatorId, patch.getCreatorId())
               .set(patch.getCreatorName() != null, PmTask::getCreatorName, patch.getCreatorName())
               .set(patch.getPlannedStart() != null, PmTask::getPlannedStart, patch.getPlannedStart())
               .set(patch.getPlannedEnd() != null, PmTask::getPlannedEnd, patch.getPlannedEnd())
               .set(patch.getBaselineStart() != null, PmTask::getBaselineStart, patch.getBaselineStart())
               .set(patch.getBaselineEnd() != null, PmTask::getBaselineEnd, patch.getBaselineEnd())
               .set(patch.getActualStart() != null, PmTask::getActualStart, patch.getActualStart())
               .set(patch.getActualEnd() != null, PmTask::getActualEnd, patch.getActualEnd())
               .set(patch.getEstimatedHours() != null, PmTask::getEstimatedHours, patch.getEstimatedHours())
               .set(patch.getRemainingHours() != null, PmTask::getRemainingHours, patch.getRemainingHours())
               .set(patch.getConsumedHours() != null, PmTask::getConsumedHours, patch.getConsumedHours())
               .set(patch.getStoryPoints() != null, PmTask::getStoryPoints, patch.getStoryPoints())
               .set(patch.getDurationDays() != null, PmTask::getDurationDays, patch.getDurationDays())
               .set(patch.getProgress() != null, PmTask::getProgress, patch.getProgress())
               .set(patch.getIsMilestone() != null, PmTask::getIsMilestone, patch.getIsMilestone())
               .set(patch.getIterationId() != null, PmTask::getIterationId, patch.getIterationId())
               .set(patch.getConstraintType() != null, PmTask::getConstraintType, patch.getConstraintType())
               .set(patch.getConstraintDate() != null, PmTask::getConstraintDate, patch.getConstraintDate())
               .set(patch.getTotalFloat() != null, PmTask::getTotalFloat, patch.getTotalFloat())
               .set(patch.getSecurityRole() != null, PmTask::getSecurityRole, patch.getSecurityRole())
               .set(patch.getExtraJson() != null, PmTask::getExtraJson, patch.getExtraJson())
               .set(patch.getTags() != null, PmTask::getTags, patch.getTags())
               .set(patch.getChangeFreeze() != null, PmTask::getChangeFreeze, patch.getChangeFreeze())
               .set(patch.getExternalId() != null, PmTask::getExternalId, patch.getExternalId())
               .set(patch.getDescription() != null, PmTask::getDescription, patch.getDescription())
               .set(PmTask::getUpdateBy, patch.getUpdateBy())
               .set(PmTask::getUpdateTime, patch.getUpdateTime())
               .setSql("version = version + 1");
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmTask> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmTask::getId, ids)
               .eq(PmTask::getDelFlag, NOT_DELETED)
               .set(PmTask::getDelFlag, DELETED)
               .set(PmTask::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public int reassignIteration(List<Long> taskIds, Long iterationId, String updateBy) {
        if (taskIds == null || taskIds.isEmpty()) {
            return 0;
        }
        // 迭代关闭批量迁移：iterationId 为 null 时显式 SET NULL 回待办，version+1 让并发编辑者感知冲突
        LambdaUpdateWrapper<PmTask> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmTask::getId, taskIds)
               .eq(PmTask::getDelFlag, NOT_DELETED)
               .set(PmTask::getIterationId, iterationId)
               .set(PmTask::getUpdateBy, updateBy)
               .set(PmTask::getUpdateTime, LocalDateTime.now())
               .setSql("version = version + 1");
        return mapper.update(null, wrapper);
    }

    @Override
    public List<PmTask> selectByProjectId(Long projectId) {
        LambdaQueryWrapper<PmTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmTask::getProjectId, projectId);
        wrapper.eq(PmTask::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }
}
