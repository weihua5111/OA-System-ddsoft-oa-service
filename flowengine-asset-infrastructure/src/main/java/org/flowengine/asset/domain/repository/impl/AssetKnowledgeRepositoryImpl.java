package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.AssetKnowledge;
import org.flowengine.asset.domain.model.query.KnowledgeQuery;
import org.flowengine.asset.domain.model.repository.AssetKnowledgeRepository;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.asset.mapper.AssetKnowledgeMapper;
import org.flowengine.infrastructure.asset.persistence.AssetKnowledgePO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class AssetKnowledgeRepositoryImpl implements AssetKnowledgeRepository {

    private final AssetKnowledgeMapper mapper;

    @Override
    public AssetKnowledge save(AssetKnowledge entity) {
        AssetKnowledgePO po = PoBridge.toPo(entity, AssetKnowledgePO.class);
        if (po.getId() == null) {
            mapper.insert(po);
        } else {
            int expected = entity.getRevision() == null ? 0 : entity.getRevision();
            if (RevisionWriter.update(mapper, po, expected) == 0) {
                throw new ServiceException("[ASSET_005] 记录已被他人修改，请刷新后重试");
            }
            entity.setRevision(expected + 1);
        }
        entity.setId(po.getId());
        return entity;
    }

    @Override
    public Optional<AssetKnowledge> findById(String tenantId, Long id) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<AssetKnowledgePO>()
                .eq(AssetKnowledgePO::getTenantId, tenantId)
                .eq(AssetKnowledgePO::getDelFlag, "0")
                .eq(AssetKnowledgePO::getId, id)))
                .map(po -> PoBridge.toDomain(po, AssetKnowledge.class));
    }

    @Override
    public Optional<AssetKnowledge> findByCode(String tenantId, String code) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<AssetKnowledgePO>()
                .eq(AssetKnowledgePO::getTenantId, tenantId)
                .eq(AssetKnowledgePO::getDelFlag, "0")
                .eq(AssetKnowledgePO::getCode, code)
                )).map(po -> PoBridge.toDomain(po, AssetKnowledge.class));
    }
    @Override
    public List<AssetKnowledge> findByFaultCode(String tenantId, String faultCode) {
        return PoBridge.toDomains(mapper.selectList(new LambdaQueryWrapper<AssetKnowledgePO>()
                .eq(AssetKnowledgePO::getTenantId, tenantId)
                .eq(AssetKnowledgePO::getDelFlag, "0")
                .eq(AssetKnowledgePO::getFaultCode, faultCode)
                ), AssetKnowledge.class);
    }

    @Override
    public List<AssetKnowledge> findRecommended(String tenantId, String faultCode, int limit)
    {
return PoBridge.toDomains(mapper.selectList(new LambdaQueryWrapper<AssetKnowledgePO>()
                .eq(AssetKnowledgePO::getTenantId, tenantId)
                .eq(AssetKnowledgePO::getDelFlag, "0")
                .eq(AssetKnowledgePO::getStatus, "ACTIVE")
                .eq(AssetKnowledgePO::getFaultCode, faultCode)
                .orderByDesc(AssetKnowledgePO::getRefCount)
                .orderByDesc(AssetKnowledgePO::getScore)
                .last("LIMIT " + Math.max(1, Math.min(limit, 100)))), AssetKnowledge.class);
    }

    @Override
    public PageResult<AssetKnowledge> selectPage(String tenantId, int pageNum, int pageSize, KnowledgeQuery query) {
        LambdaQueryWrapper<AssetKnowledgePO> w = new LambdaQueryWrapper<AssetKnowledgePO>()
                .eq(AssetKnowledgePO::getTenantId, tenantId)
                .eq(AssetKnowledgePO::getDelFlag, "0");
        if (query.keyword() != null && !query.keyword().isBlank()) w.like(AssetKnowledgePO::getCode, query.keyword());
        if (query.faultCode() != null && !query.faultCode().isBlank()) w.eq(AssetKnowledgePO::getFaultCode, query.faultCode());
        if (query.status() != null && !query.status().isBlank()) w.eq(AssetKnowledgePO::getStatus, query.status());
        w.orderByDesc(AssetKnowledgePO::getCreateTime);
        IPage<AssetKnowledgePO> page = mapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(PoBridge.toDomains(page.getRecords(), AssetKnowledge.class),
                page.getTotal(), pageNum, pageSize);
    }
}
