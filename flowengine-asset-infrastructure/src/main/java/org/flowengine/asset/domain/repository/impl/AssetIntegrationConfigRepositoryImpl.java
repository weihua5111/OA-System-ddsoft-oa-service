package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.AssetIntegrationConfig;
import org.flowengine.asset.domain.model.query.IntegrationConfigQuery;
import org.flowengine.asset.domain.model.repository.AssetIntegrationConfigRepository;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.asset.mapper.AssetIntegrationConfigMapper;
import org.flowengine.infrastructure.asset.persistence.AssetIntegrationConfigPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class AssetIntegrationConfigRepositoryImpl implements AssetIntegrationConfigRepository {

    private final AssetIntegrationConfigMapper mapper;

    @Override
    public AssetIntegrationConfig save(AssetIntegrationConfig entity) {
        AssetIntegrationConfigPO po = PoBridge.toPo(entity, AssetIntegrationConfigPO.class);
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
    public Optional<AssetIntegrationConfig> findById(String tenantId, Long id) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<AssetIntegrationConfigPO>()
                .eq(AssetIntegrationConfigPO::getTenantId, tenantId)
                .eq(AssetIntegrationConfigPO::getDelFlag, "0")
                .eq(AssetIntegrationConfigPO::getId, id)))
                .map(po -> PoBridge.toDomain(po, AssetIntegrationConfig.class));
    }

    @Override
    public Optional<AssetIntegrationConfig> findByConfigCode(String tenantId, String configCode) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<AssetIntegrationConfigPO>()
                .eq(AssetIntegrationConfigPO::getTenantId, tenantId)
                .eq(AssetIntegrationConfigPO::getDelFlag, "0")
                .eq(AssetIntegrationConfigPO::getConfigCode, configCode)
                )).map(po -> PoBridge.toDomain(po, AssetIntegrationConfig.class));
    }

    @Override
    public PageResult<AssetIntegrationConfig> selectPage(String tenantId, int pageNum, int pageSize, IntegrationConfigQuery query) {
        LambdaQueryWrapper<AssetIntegrationConfigPO> w = new LambdaQueryWrapper<AssetIntegrationConfigPO>()
                .eq(AssetIntegrationConfigPO::getTenantId, tenantId)
                .eq(AssetIntegrationConfigPO::getDelFlag, "0");
        if (query.keyword() != null && !query.keyword().isBlank()) w.like(AssetIntegrationConfigPO::getConfigCode, query.keyword());
        if (query.integrationType() != null && !query.integrationType().isBlank()) w.eq(AssetIntegrationConfigPO::getIntegrationType, query.integrationType());
        if (query.status() != null && !query.status().isBlank()) w.eq(AssetIntegrationConfigPO::getStatus, query.status());
        w.orderByDesc(AssetIntegrationConfigPO::getCreateTime);
        IPage<AssetIntegrationConfigPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(PoBridge.toDomains(page.getRecords(), AssetIntegrationConfig.class),
                page.getTotal(), pageNum, pageSize);
    }
}
