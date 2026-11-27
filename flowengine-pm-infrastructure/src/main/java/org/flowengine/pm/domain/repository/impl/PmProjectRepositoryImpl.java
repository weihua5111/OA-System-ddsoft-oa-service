package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmProjectMapper;
import org.flowengine.pm.domain.model.entity.PmProject;
import org.flowengine.pm.domain.repository.PmProjectRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_project 仓储实现（20261127-chenweihua：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE） */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmProjectRepositoryImpl implements PmProjectRepository {

    private final PmProjectMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmProject selectById(Long id) {
        LambdaQueryWrapper<PmProject> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmProject::getId, id);
        wrapper.eq(PmProject::getDelFlag, NOT_DELETED);
        return mapper.selectOne(wrapper);
    }

    @Override
    public List<PmProject> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmProject> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmProject::getId, ids);
        wrapper.eq(PmProject::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public List<PmProject> selectList(LambdaQueryWrapper<PmProject> wrapper) {
        wrapper.eq(PmProject::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public IPage<PmProject> selectPage(IPage<PmProject> page, LambdaQueryWrapper<PmProject> wrapper) {
        wrapper.eq(PmProject::getDelFlag, NOT_DELETED);
        return mapper.selectPage(page, wrapper);
    }

    @Override
    public long selectCount(LambdaQueryWrapper<PmProject> wrapper) {
        wrapper.eq(PmProject::getDelFlag, NOT_DELETED);
        return mapper.selectCount(wrapper);
    }

    @Override
    public int insert(PmProject entity) {
        return mapper.insert(entity);
    }

    @Override
    public int updateWithVersion(PmProject patch, Integer expectedVersion) {
        LambdaUpdateWrapper<PmProject> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmProject::getId, patch.getId());
        wrapper.eq(PmProject::getDelFlag, NOT_DELETED);
        if (expectedVersion != null) {
            wrapper.eq(PmProject::getVersion, expectedVersion);
        }
        wrapper
               .set(patch.getProjectCode() != null, PmProject::getProjectCode, patch.getProjectCode())
               .set(patch.getProjectKey() != null, PmProject::getProjectKey, patch.getProjectKey())
               .set(patch.getName() != null, PmProject::getName, patch.getName())
               .set(patch.getProgramId() != null, PmProject::getProgramId, patch.getProgramId())
               .set(patch.getTypeId() != null, PmProject::getTypeId, patch.getTypeId())
               .set(patch.getTypeCode() != null, PmProject::getTypeCode, patch.getTypeCode())
               .set(patch.getTemplateVersion() != null, PmProject::getTemplateVersion, patch.getTemplateVersion())
               .set(patch.getConfigJson() != null, PmProject::getConfigJson, patch.getConfigJson())
               .set(patch.getStatus() != null, PmProject::getStatus, patch.getStatus())
               .set(patch.getSponsorId() != null, PmProject::getSponsorId, patch.getSponsorId())
               .set(patch.getSponsorName() != null, PmProject::getSponsorName, patch.getSponsorName())
               .set(patch.getManagerId() != null, PmProject::getManagerId, patch.getManagerId())
               .set(patch.getManagerName() != null, PmProject::getManagerName, patch.getManagerName())
               .set(patch.getDeptId() != null, PmProject::getDeptId, patch.getDeptId())
               .set(patch.getVisibility() != null, PmProject::getVisibility, patch.getVisibility())
               .set(patch.getPriority() != null, PmProject::getPriority, patch.getPriority())
               .set(patch.getHealth() != null, PmProject::getHealth, patch.getHealth())
               .set(patch.getHealthManual() != null, PmProject::getHealthManual, patch.getHealthManual())
               .set(patch.getHealthReason() != null, PmProject::getHealthReason, patch.getHealthReason())
               .set(patch.getDescription() != null, PmProject::getDescription, patch.getDescription())
               .set(patch.getObjectives() != null, PmProject::getObjectives, patch.getObjectives())
               .set(patch.getScope() != null, PmProject::getScope, patch.getScope())
               .set(patch.getBusinessCase() != null, PmProject::getBusinessCase, patch.getBusinessCase())
               .set(patch.getPlannedStart() != null, PmProject::getPlannedStart, patch.getPlannedStart())
               .set(patch.getPlannedEnd() != null, PmProject::getPlannedEnd, patch.getPlannedEnd())
               .set(patch.getActualStart() != null, PmProject::getActualStart, patch.getActualStart())
               .set(patch.getActualEnd() != null, PmProject::getActualEnd, patch.getActualEnd())
               .set(patch.getForecastEnd() != null, PmProject::getForecastEnd, patch.getForecastEnd())
               .set(patch.getProgress() != null, PmProject::getProgress, patch.getProgress())
               .set(patch.getBudgetTotal() != null, PmProject::getBudgetTotal, patch.getBudgetTotal())
               .set(patch.getCurrentStageId() != null, PmProject::getCurrentStageId, patch.getCurrentStageId())
               .set(patch.getTaskSeq() != null, PmProject::getTaskSeq, patch.getTaskSeq())
               .set(patch.getRiskSeq() != null, PmProject::getRiskSeq, patch.getRiskSeq())
               .set(patch.getIssueSeq() != null, PmProject::getIssueSeq, patch.getIssueSeq())
               .set(patch.getChangeSeq() != null, PmProject::getChangeSeq, patch.getChangeSeq())
               .set(patch.getReviewNote() != null, PmProject::getReviewNote, patch.getReviewNote())
               .set(PmProject::getUpdateBy, patch.getUpdateBy())
               .set(PmProject::getUpdateTime, patch.getUpdateTime())
               .setSql("version = version + 1");
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmProject> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmProject::getId, ids)
               .eq(PmProject::getDelFlag, NOT_DELETED)
               .set(PmProject::getDelFlag, DELETED)
               .set(PmProject::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<PmProject> selectByCodePrefixIncludeDeleted(String prefix) {
        LambdaQueryWrapper<PmProject> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(PmProject::getId, PmProject::getProjectCode, PmProject::getProjectKey);
        wrapper.and(w -> w.likeRight(PmProject::getProjectCode, prefix)
                .or().likeRight(PmProject::getProjectKey, prefix));
        return mapper.selectList(wrapper);
    }

    @Override
    public PmProject selectByIdIncludeDeleted(Long id) {
        LambdaQueryWrapper<PmProject> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmProject::getId, id);
        return mapper.selectOne(wrapper);
    }

    @Override
    public List<PmProject> selectByManagerIdIncludeDeleted(Long managerId) {
        LambdaQueryWrapper<PmProject> wrapper = new LambdaQueryWrapper<>();
        // 回收站批次可见性鉴权只需轻量列，不带 config_json 大字段
        wrapper.select(PmProject::getId, PmProject::getName, PmProject::getManagerId,
                PmProject::getStatus, PmProject::getDelFlag);
        wrapper.eq(PmProject::getManagerId, managerId);
        return mapper.selectList(wrapper);
    }
}
