package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.AssetKnowledgeUsage;
import org.flowengine.asset.domain.model.query.KnowledgeUsageQuery;
import org.flowengine.asset.domain.model.repository.AssetKnowledgeUsageRepository;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.asset.mapper.AssetKnowledgeUsageMapper;
import org.flowengine.infrastructure.asset.persistence.AssetKnowledgeUsagePO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class AssetKnowledgeUsageRepositoryImpl implements AssetKnowledgeUsageRepository {

    private final AssetKnowledgeUsageMapper mapper;

    @Override
    public AssetKnowledgeUsage save(AssetKnowledgeUsage entity) {
        AssetKnowledgeUsagePO po = PoBridge.toPo(entity, AssetKnowledgeUsagePO.class);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity;
    }

    @Override
    public Optional<AssetKnowledgeUsage> findById(String tenantId, Long id) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<AssetKnowledgeUsagePO>()
                .eq(AssetKnowledgeUsagePO::getTenantId, tenantId)
                .eq(AssetKnowledgeUsagePO::getDelFlag, "0")
                .eq(AssetKnowledgeUsagePO::getId, id)))
                .map(po -> PoBridge.toDomain(po, AssetKnowledgeUsage.class));
    }

    @Override
    public List<AssetKnowledgeUsage> findByKnowledgeId(String tenantId, Long knowledgeId) {
        return PoBridge.toDomains(mapper.selectList(new LambdaQueryWrapper<AssetKnowledgeUsagePO>()
                .eq(AssetKnowledgeUsagePO::getTenantId, tenantId)
                .eq(AssetKnowledgeUsagePO::getDelFlag, "0")
                .eq(AssetKnowledgeUsagePO::getKnowledgeId, knowledgeId)
                ), AssetKnowledgeUsage.class);
    }

    @Override
    public PageResult<AssetKnowledgeUsage> selectPage(String tenantId, int pageNum, int pageSize, KnowledgeUsageQuery query) {
        LambdaQueryWrapper<AssetKnowledgeUsagePO> w = new LambdaQueryWrapper<AssetKnowledgeUsagePO>()
                .eq(AssetKnowledgeUsagePO::getTenantId, tenantId)
                .eq(AssetKnowledgeUsagePO::getDelFlag, "0");
        if (query.knowledgeId() != null) w.eq(AssetKnowledgeUsagePO::getKnowledgeId, query.knowledgeId());
        if (query.woNo() != null && !query.woNo().isBlank()) w.eq(AssetKnowledgeUsagePO::getWoNo, query.woNo());
        w.orderByDesc(AssetKnowledgeUsagePO::getCreateTime);
        IPage<AssetKnowledgeUsagePO> page = mapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(PoBridge.toDomains(page.getRecords(), AssetKnowledgeUsage.class),
                page.getTotal(), pageNum, pageSize);
    }
}
