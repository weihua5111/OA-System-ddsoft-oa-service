package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmStageMapper;
import org.flowengine.pm.domain.model.entity.PmStage;
import org.flowengine.pm.domain.repository.PmStageRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_stage 仓储实现（20261127-chenweihua：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE） */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmStageRepositoryImpl implements PmStageRepository {

    private final PmStageMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmStage selectById(Long id) {
        LambdaQueryWrapper<PmStage> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmStage::getId, id);
        wrapper.eq(PmStage::getDelFlag, NOT_DELETED);
        return mapper.selectOne(wrapper);
    }

    @Override
    public List<PmStage> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmStage> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmStage::getId, ids);
        wrapper.eq(PmStage::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public List<PmStage> selectList(LambdaQueryWrapper<PmStage> wrapper) {
        wrapper.eq(PmStage::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public IPage<PmStage> selectPage(IPage<PmStage> page, LambdaQueryWrapper<PmStage> wrapper) {
        wrapper.eq(PmStage::getDelFlag, NOT_DELETED);
        return mapper.selectPage(page, wrapper);
    }

    @Override
    public long selectCount(LambdaQueryWrapper<PmStage> wrapper) {
        wrapper.eq(PmStage::getDelFlag, NOT_DELETED);
        return mapper.selectCount(wrapper);
    }

    @Override
    public int insert(PmStage entity) {
        return mapper.insert(entity);
    }

    @Override
    public int updateWithVersion(PmStage patch, Integer expectedVersion) {
        LambdaUpdateWrapper<PmStage> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmStage::getId, patch.getId());
        wrapper.eq(PmStage::getDelFlag, NOT_DELETED);
        if (expectedVersion != null) {
            wrapper.eq(PmStage::getVersion, expectedVersion);
        }
        wrapper
               .set(patch.getProjectId() != null, PmStage::getProjectId, patch.getProjectId())
               .set(patch.getName() != null, PmStage::getName, patch.getName())
               .set(patch.getSortNo() != null, PmStage::getSortNo, patch.getSortNo())
               .set(patch.getPlannedStart() != null, PmStage::getPlannedStart, patch.getPlannedStart())
               .set(patch.getPlannedEnd() != null, PmStage::getPlannedEnd, patch.getPlannedEnd())
               .set(patch.getActualStart() != null, PmStage::getActualStart, patch.getActualStart())
               .set(patch.getActualEnd() != null, PmStage::getActualEnd, patch.getActualEnd())
               .set(patch.getGateChecklistJson() != null, PmStage::getGateChecklistJson, patch.getGateChecklistJson())
               .set(patch.getGateResult() != null, PmStage::getGateResult, patch.getGateResult())
               .set(patch.getGateBy() != null, PmStage::getGateBy, patch.getGateBy())
               .set(patch.getGateAt() != null, PmStage::getGateAt, patch.getGateAt())
               .set(patch.getStatus() != null, PmStage::getStatus, patch.getStatus())
               .set(PmStage::getUpdateBy, patch.getUpdateBy())
               .set(PmStage::getUpdateTime, patch.getUpdateTime())
               .setSql("version = version + 1");
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmStage> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmStage::getId, ids)
               .eq(PmStage::getDelFlag, NOT_DELETED)
               .set(PmStage::getDelFlag, DELETED)
               .set(PmStage::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<PmStage> selectByProjectId(Long projectId) {
        LambdaQueryWrapper<PmStage> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmStage::getProjectId, projectId);
        wrapper.eq(PmStage::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }
}
