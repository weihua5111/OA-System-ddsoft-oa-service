package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.AssetApiKey;
import org.flowengine.asset.domain.model.query.ApiKeyQuery;
import org.flowengine.asset.domain.model.repository.AssetApiKeyRepository;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.asset.mapper.AssetApiKeyMapper;
import org.flowengine.infrastructure.asset.persistence.AssetApiKeyPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class AssetApiKeyRepositoryImpl implements AssetApiKeyRepository {

    private final AssetApiKeyMapper mapper;

    @Override
    public AssetApiKey save(AssetApiKey entity) {
        AssetApiKeyPO po = PoBridge.toPo(entity, AssetApiKeyPO.class);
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
    public Optional<AssetApiKey> findById(String tenantId, Long id) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<AssetApiKeyPO>()
                .eq(AssetApiKeyPO::getTenantId, tenantId)
                .eq(AssetApiKeyPO::getDelFlag, "0")
                .eq(AssetApiKeyPO::getId, id)))
                .map(po -> PoBridge.toDomain(po, AssetApiKey.class));
    }

    @Override
    public Optional<AssetApiKey> findByAccessKey(String tenantId, String accessKey) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<AssetApiKeyPO>()
                .eq(AssetApiKeyPO::getTenantId, tenantId)
                .eq(AssetApiKeyPO::getDelFlag, "0")
                .eq(AssetApiKeyPO::getAccessKey, accessKey)
                )).map(po -> PoBridge.toDomain(po, AssetApiKey.class));
    }

    @Override
    public PageResult<AssetApiKey> selectPage(String tenantId, int pageNum, int pageSize, ApiKeyQuery query) {
        LambdaQueryWrapper<AssetApiKeyPO> w = new LambdaQueryWrapper<AssetApiKeyPO>()
                .eq(AssetApiKeyPO::getTenantId, tenantId)
                .eq(AssetApiKeyPO::getDelFlag, "0");
        if (query.keyword() != null && !query.keyword().isBlank()) w.like(AssetApiKeyPO::getAccessKey, query.keyword());
        if (query.status() != null && !query.status().isBlank()) w.eq(AssetApiKeyPO::getStatus, query.status());
        w.orderByDesc(AssetApiKeyPO::getCreateTime);
        IPage<AssetApiKeyPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(PoBridge.toDomains(page.getRecords(), AssetApiKey.class),
                page.getTotal(), pageNum, pageSize);
    }
}
