package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmChangeMapper;
import org.flowengine.pm.domain.model.entity.PmChange;
import org.flowengine.pm.domain.repository.PmChangeRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_change 仓储实现（20261127-chenweihua：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE） */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmChangeRepositoryImpl implements PmChangeRepository {

    private final PmChangeMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmChange selectById(Long id) {
        LambdaQueryWrapper<PmChange> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmChange::getId, id);
        wrapper.eq(PmChange::getDelFlag, NOT_DELETED);
        return mapper.selectOne(wrapper);
    }

    @Override
    public List<PmChange> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmChange> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmChange::getId, ids);
        wrapper.eq(PmChange::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public List<PmChange> selectList(LambdaQueryWrapper<PmChange> wrapper) {
        wrapper.eq(PmChange::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public IPage<PmChange> selectPage(IPage<PmChange> page, LambdaQueryWrapper<PmChange> wrapper) {
        wrapper.eq(PmChange::getDelFlag, NOT_DELETED);
        return mapper.selectPage(page, wrapper);
    }

    @Override
    public long selectCount(LambdaQueryWrapper<PmChange> wrapper) {
        wrapper.eq(PmChange::getDelFlag, NOT_DELETED);
        return mapper.selectCount(wrapper);
    }

    @Override
    public int insert(PmChange entity) {
        return mapper.insert(entity);
    }

    @Override
    public int updateWithVersion(PmChange patch, Integer expectedVersion) {
        LambdaUpdateWrapper<PmChange> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmChange::getId, patch.getId());
        wrapper.eq(PmChange::getDelFlag, NOT_DELETED);
        if (expectedVersion != null) {
            wrapper.eq(PmChange::getVersion, expectedVersion);
        }
        wrapper
               .set(patch.getProjectId() != null, PmChange::getProjectId, patch.getProjectId())
               .set(patch.getChangeCode() != null, PmChange::getChangeCode, patch.getChangeCode())
               .set(patch.getTitle() != null, PmChange::getTitle, patch.getTitle())
               .set(patch.getSource() != null, PmChange::getSource, patch.getSource())
               .set(patch.getDescription() != null, PmChange::getDescription, patch.getDescription())
               .set(patch.getReason() != null, PmChange::getReason, patch.getReason())
               .set(patch.getImpactScope() != null, PmChange::getImpactScope, patch.getImpactScope())
               .set(patch.getImpactDays() != null, PmChange::getImpactDays, patch.getImpactDays())
               .set(patch.getImpactCost() != null, PmChange::getImpactCost, patch.getImpactCost())
               .set(patch.getImpactResource() != null, PmChange::getImpactResource, patch.getImpactResource())
               .set(patch.getImpactRisk() != null, PmChange::getImpactRisk, patch.getImpactRisk())
               .set(patch.getStatus() != null, PmChange::getStatus, patch.getStatus())
               .set(patch.getDecidedId() != null, PmChange::getDecidedId, patch.getDecidedId())
               .set(patch.getDecidedName() != null, PmChange::getDecidedName, patch.getDecidedName())
               .set(patch.getDecidedAt() != null, PmChange::getDecidedAt, patch.getDecidedAt())
               .set(patch.getDecisionNote() != null, PmChange::getDecisionNote, patch.getDecisionNote())
               .set(patch.getImplementTaskId() != null, PmChange::getImplementTaskId, patch.getImplementTaskId())
               .set(patch.getBaselineId() != null, PmChange::getBaselineId, patch.getBaselineId())
               .set(PmChange::getUpdateBy, patch.getUpdateBy())
               .set(PmChange::getUpdateTime, patch.getUpdateTime())
               .setSql("version = version + 1");
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmChange> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmChange::getId, ids)
               .eq(PmChange::getDelFlag, NOT_DELETED)
               .set(PmChange::getDelFlag, DELETED)
               .set(PmChange::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<PmChange> selectByProjectId(Long projectId) {
        LambdaQueryWrapper<PmChange> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmChange::getProjectId, projectId);
        wrapper.eq(PmChange::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }
}
