package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.AssetEvent;
import org.flowengine.asset.domain.model.query.EventQuery;
import org.flowengine.asset.domain.model.repository.AssetEventRepository;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.asset.mapper.AssetEventMapper;
import org.flowengine.infrastructure.asset.persistence.AssetEventPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class AssetEventRepositoryImpl implements AssetEventRepository {

    private final AssetEventMapper mapper;

    @Override
    public AssetEvent save(AssetEvent event) {
        AssetEventPO po = PoBridge.toPo(event, AssetEventPO.class);
        mapper.insert(po);
        event.setId(po.getId());
        return event;
    }

    @Override
    public PageResult<AssetEvent> findPage(String tenantId, Long assetId, int pageNum, int pageSize,
                                           EventQuery query) {
        LambdaQueryWrapper<AssetEventPO> w = new LambdaQueryWrapper<AssetEventPO>()
                .eq(AssetEventPO::getTenantId, tenantId)
                .eq(AssetEventPO::getAssetId, assetId)
                .eq(AssetEventPO::getDelFlag, "0");
        if (query.eventType() != null && !query.eventType().isBlank()) {
            w.eq(AssetEventPO::getEventType, query.eventType());
        }
        w.orderByDesc(AssetEventPO::getEventTime);
        IPage<AssetEventPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(PoBridge.toDomains(page.getRecords(), AssetEvent.class),
                page.getTotal(), pageNum, pageSize);
    }
}
