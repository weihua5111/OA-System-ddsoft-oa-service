package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.AssetWebhookSub;
import org.flowengine.asset.domain.model.query.WebhookSubQuery;
import org.flowengine.asset.domain.model.repository.AssetWebhookSubRepository;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.asset.mapper.AssetWebhookSubMapper;
import org.flowengine.infrastructure.asset.persistence.AssetWebhookSubPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class AssetWebhookSubRepositoryImpl implements AssetWebhookSubRepository {

    private final AssetWebhookSubMapper mapper;

    @Override
    public AssetWebhookSub save(AssetWebhookSub entity) {
        AssetWebhookSubPO po = PoBridge.toPo(entity, AssetWebhookSubPO.class);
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
    public Optional<AssetWebhookSub> findById(String tenantId, Long id) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<AssetWebhookSubPO>()
                .eq(AssetWebhookSubPO::getTenantId, tenantId)
                .eq(AssetWebhookSubPO::getDelFlag, "0")
                .eq(AssetWebhookSubPO::getId, id)))
                .map(po -> PoBridge.toDomain(po, AssetWebhookSub.class));
    }

    @Override
    public List<AssetWebhookSub> findByStatus(String tenantId, String status) {
        return PoBridge.toDomains(mapper.selectList(new LambdaQueryWrapper<AssetWebhookSubPO>()
                .eq(AssetWebhookSubPO::getTenantId, tenantId)
                .eq(AssetWebhookSubPO::getDelFlag, "0")
                .eq(AssetWebhookSubPO::getStatus, status)
                ), AssetWebhookSub.class);
    }

    @Override
    public PageResult<AssetWebhookSub> selectPage(String tenantId, int pageNum, int pageSize, WebhookSubQuery query) {
        LambdaQueryWrapper<AssetWebhookSubPO> w = new LambdaQueryWrapper<AssetWebhookSubPO>()
                .eq(AssetWebhookSubPO::getTenantId, tenantId)
                .eq(AssetWebhookSubPO::getDelFlag, "0");
        if (query.keyword() != null && !query.keyword().isBlank()) w.like(AssetWebhookSubPO::getSubName, query.keyword());
        if (query.status() != null && !query.status().isBlank()) w.eq(AssetWebhookSubPO::getStatus, query.status());
        w.orderByDesc(AssetWebhookSubPO::getCreateTime);
        IPage<AssetWebhookSubPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(PoBridge.toDomains(page.getRecords(), AssetWebhookSub.class),
                page.getTotal(), pageNum, pageSize);
    }
}
