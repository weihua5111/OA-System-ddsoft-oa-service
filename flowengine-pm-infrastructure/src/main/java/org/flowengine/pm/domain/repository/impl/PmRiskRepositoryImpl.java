package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmRiskMapper;
import org.flowengine.infrastructure.pm.persistence.PmRiskPO;
import org.flowengine.infrastructure.pm.persistence.converter.PmRiskConverter;
import org.flowengine.pm.domain.model.entity.PmRisk;
import org.flowengine.pm.domain.repository.PmRiskRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_risk 仓储实现（：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE） */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmRiskRepositoryImpl implements PmRiskRepository {

    private final PmRiskMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmRisk selectById(Long id) {
        LambdaQueryWrapper<PmRiskPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(::getId, id);
        wrapper.eq(::getDelFlag, NOT_DELETED);
        return PmRiskConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<PmRisk> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmRiskPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(::getId, ids);
        wrapper.eq(::getDelFlag, NOT_DELETED);
        return PmRiskConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public List<PmRisk> selectList(LambdaQueryWrapper<PmRiskPO> wrapper) {
        wrapper.eq(::getDelFlag, NOT_DELETED);
        return PmRiskConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public IPage<PmRisk> selectPage(IPage<PmRisk> page, LambdaQueryWrapper<PmRiskPO> wrapper) {
        wrapper.eq(::getDelFlag, NOT_DELETED);
        return mapper.selectPage(page, wrapper);
    }

    @Override
    public long selectCount(LambdaQueryWrapper<PmRiskPO> wrapper) {
        wrapper.eq(::getDelFlag, NOT_DELETED);
        return mapper.selectCount(wrapper);
    }

    @Override
    public int insert(PmRisk entity) {
        PmRiskPO po = PmRiskConverter.toPO(entity);
        int rows = mapper.insert(po);
        // 雪花 ID 由 MP 在 PO 侧生成，必须回写域实体（调用方 insert 后即读 entity.getId()）
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int updateWithVersion(PmRisk patch, Integer expectedVersion) {
        LambdaUpdateWrapper<PmRiskPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(::getId, patch.getId());
        wrapper.eq(::getDelFlag, NOT_DELETED);
        if (expectedVersion != null) {
            wrapper.eq(::getVersion, expectedVersion);
        }
        wrapper
               .set(patch.getProjectId() != null, ::getProjectId, patch.getProjectId())
               .set(patch.getRiskCode() != null, ::getRiskCode, patch.getRiskCode())
               .set(patch.getDescription() != null, ::getDescription, patch.getDescription())
               .set(patch.getCategory() != null, ::getCategory, patch.getCategory())
               .set(patch.getProbability() != null, ::getProbability, patch.getProbability())
               .set(patch.getImpact() != null, ::getImpact, patch.getImpact())
               .set(patch.getScore() != null, ::getScore, patch.getScore())
               .set(patch.getLevel() != null, ::getLevel, patch.getLevel())
               .set(patch.getStrategy() != null, ::getStrategy, patch.getStrategy())
               .set(patch.getOwnerId() != null, ::getOwnerId, patch.getOwnerId())
               .set(patch.getOwnerName() != null, ::getOwnerName, patch.getOwnerName())
               .set(patch.getTriggerCondition() != null, ::getTriggerCondition, patch.getTriggerCondition())
               .set(patch.getResponseTaskId() != null, ::getResponseTaskId, patch.getResponseTaskId())
               .set(patch.getStatus() != null, ::getStatus, patch.getStatus())
               .set(patch.getIssueId() != null, ::getIssueId, patch.getIssueId())
               .set(::getUpdateBy, patch.getUpdateBy())
               .set(::getUpdateTime, patch.getUpdateTime())
               .setSql("version = version + 1");
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmRiskPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(::getId, ids)
               .eq(::getDelFlag, NOT_DELETED)
               .set(::getDelFlag, DELETED)
               .set(::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<PmRisk> selectByProjectId(Long projectId) {
        LambdaQueryWrapper<PmRiskPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(::getProjectId, projectId);
        wrapper.eq(::getDelFlag, NOT_DELETED);
        return PmRiskConverter.toDomainList(mapper.selectList(wrapper));
    }
}
