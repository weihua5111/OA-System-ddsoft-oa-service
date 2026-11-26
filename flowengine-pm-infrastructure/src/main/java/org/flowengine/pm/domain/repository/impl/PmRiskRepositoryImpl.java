package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmRiskMapper;
import org.flowengine.pm.domain.model.entity.PmRisk;
import org.flowengine.pm.domain.repository.PmRiskRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_risk 仓储实现（20261127-chenweihua：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE） */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmRiskRepositoryImpl implements PmRiskRepository {

    private final PmRiskMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmRisk selectById(Long id) {
        LambdaQueryWrapper<PmRisk> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmRisk::getId, id);
        wrapper.eq(PmRisk::getDelFlag, NOT_DELETED);
        return mapper.selectOne(wrapper);
    }

    @Override
    public List<PmRisk> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmRisk> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmRisk::getId, ids);
        wrapper.eq(PmRisk::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public List<PmRisk> selectList(LambdaQueryWrapper<PmRisk> wrapper) {
        wrapper.eq(PmRisk::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public IPage<PmRisk> selectPage(IPage<PmRisk> page, LambdaQueryWrapper<PmRisk> wrapper) {
        wrapper.eq(PmRisk::getDelFlag, NOT_DELETED);
        return mapper.selectPage(page, wrapper);
    }

    @Override
    public long selectCount(LambdaQueryWrapper<PmRisk> wrapper) {
        wrapper.eq(PmRisk::getDelFlag, NOT_DELETED);
        return mapper.selectCount(wrapper);
    }

    @Override
    public int insert(PmRisk entity) {
        return mapper.insert(entity);
    }

    @Override
    public int updateWithVersion(PmRisk patch, Integer expectedVersion) {
        LambdaUpdateWrapper<PmRisk> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmRisk::getId, patch.getId());
        wrapper.eq(PmRisk::getDelFlag, NOT_DELETED);
        if (expectedVersion != null) {
            wrapper.eq(PmRisk::getVersion, expectedVersion);
        }
        wrapper
               .set(patch.getProjectId() != null, PmRisk::getProjectId, patch.getProjectId())
               .set(patch.getRiskCode() != null, PmRisk::getRiskCode, patch.getRiskCode())
               .set(patch.getDescription() != null, PmRisk::getDescription, patch.getDescription())
               .set(patch.getCategory() != null, PmRisk::getCategory, patch.getCategory())
               .set(patch.getProbability() != null, PmRisk::getProbability, patch.getProbability())
               .set(patch.getImpact() != null, PmRisk::getImpact, patch.getImpact())
               .set(patch.getScore() != null, PmRisk::getScore, patch.getScore())
               .set(patch.getLevel() != null, PmRisk::getLevel, patch.getLevel())
               .set(patch.getStrategy() != null, PmRisk::getStrategy, patch.getStrategy())
               .set(patch.getOwnerId() != null, PmRisk::getOwnerId, patch.getOwnerId())
               .set(patch.getOwnerName() != null, PmRisk::getOwnerName, patch.getOwnerName())
               .set(patch.getTriggerCondition() != null, PmRisk::getTriggerCondition, patch.getTriggerCondition())
               .set(patch.getResponseTaskId() != null, PmRisk::getResponseTaskId, patch.getResponseTaskId())
               .set(patch.getStatus() != null, PmRisk::getStatus, patch.getStatus())
               .set(patch.getIssueId() != null, PmRisk::getIssueId, patch.getIssueId())
               .set(PmRisk::getUpdateBy, patch.getUpdateBy())
               .set(PmRisk::getUpdateTime, patch.getUpdateTime())
               .setSql("version = version + 1");
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmRisk> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmRisk::getId, ids)
               .eq(PmRisk::getDelFlag, NOT_DELETED)
               .set(PmRisk::getDelFlag, DELETED)
               .set(PmRisk::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<PmRisk> selectByProjectId(Long projectId) {
        LambdaQueryWrapper<PmRisk> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmRisk::getProjectId, projectId);
        wrapper.eq(PmRisk::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }
}
