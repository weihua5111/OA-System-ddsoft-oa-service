package org.flowengine.indicator.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.indicator.domain.model.IndRelation;
import org.flowengine.indicator.domain.repository.IndRelationRepository;
import org.flowengine.indicator.infrastructure.mapper.IndRelationMapper;
import org.flowengine.indicator.infrastructure.persistence.IndRelationPO;
import org.flowengine.indicator.infrastructure.persistence.converter.IndGovernanceConverter;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 20261115-chenweihua
 * 指标关系仓储实现。按 id 升序即种子插入序（REL-{id}-1 关联在前、REL-{id}-2 构成在后）。
 */
@RequiredArgsConstructor
@Repository
public class IndRelationRepositoryImpl implements IndRelationRepository {

    private final IndRelationMapper mapper;

    private static final String NOT_DELETED = "0";

    @Override
    public List<IndRelation> findByIndicatorId(String indicatorId) {
        LambdaQueryWrapper<IndRelationPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(IndRelationPO::getIndicatorId, indicatorId)
            .eq(IndRelationPO::getDelFlag, NOT_DELETED)
            .orderByAsc(IndRelationPO::getId);
        return mapper.selectList(wrapper).stream().map(IndGovernanceConverter::toRelation).toList();
    }

    @Override
    public void save(String indicatorId, IndRelation relation) {
        IndRelationPO po = IndGovernanceConverter.toRelationPO(indicatorId, relation);
        IndRelationPO existing = po.getId() != null ? mapper.selectById(po.getId()) : null;
        if (existing != null && NOT_DELETED.equals(existing.getDelFlag())) {
            po.setUpdateBy(IndWriteSupport.userId());
            po.setUpdateTime(IndWriteSupport.now());
            mapper.updateById(po);
            return;
        }
        if (po.getId() == null || po.getId().isBlank()) {
            po.setId(com.baomidou.mybatisplus.core.toolkit.IdWorker.getIdStr());
        }
        po.setDelFlag(NOT_DELETED);
        po.setTenantId(IndWriteSupport.tenantId());
        Long userId = IndWriteSupport.userId();
        java.time.LocalDateTime now = IndWriteSupport.now();
        po.setCreateBy(userId);
        po.setCreateTime(now);
        po.setUpdateBy(userId);
        po.setUpdateTime(now);
        mapper.insert(po);
    }

    @Override
    public void removeById(String indicatorId, String relationId) {
        IndRelationPO tomb = new IndRelationPO();
        tomb.setDelFlag(IndWriteSupport.DELETED);
        tomb.setUpdateBy(IndWriteSupport.userId());
        tomb.setUpdateTime(IndWriteSupport.now());
        mapper.update(tomb, new LambdaQueryWrapper<IndRelationPO>()
            .eq(IndRelationPO::getId, relationId)
            .eq(IndRelationPO::getIndicatorId, indicatorId));
    }
}