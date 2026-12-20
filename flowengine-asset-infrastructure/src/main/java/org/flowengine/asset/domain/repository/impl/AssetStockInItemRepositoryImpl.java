package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.AssetStockInItem;
import org.flowengine.asset.domain.model.repository.AssetStockInItemRepository;
import org.flowengine.infrastructure.asset.mapper.AssetStockInItemMapper;
import org.flowengine.infrastructure.asset.persistence.AssetStockInItemPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
@RequiredArgsConstructor
public class AssetStockInItemRepositoryImpl implements AssetStockInItemRepository {

    private final AssetStockInItemMapper mapper;

    @Override
    public AssetStockInItem save(AssetStockInItem item) {
        AssetStockInItemPO po = PoBridge.toPo(item, AssetStockInItemPO.class);
        if (po.getId() == null) {
            mapper.insert(po);
        } else {
            // 显式乐观锁：返回 0 说明明细被他人改过，不能静默覆盖
            int expected = item.getRevision() == null ? 0 : item.getRevision();
            if (RevisionWriter.update(mapper, po, expected) == 0) {
                throw new ServiceException("[ASSET_005] 明细已被他人修改，请刷新后重试");
            }
            item.setRevision(expected + 1);
        }
        item.setId(po.getId());
        return item;
    }

    @Override
    public List<AssetStockInItem> findByStockInId(String tenantId, Long stockInId) {
        return PoBridge.toDomains(mapper.selectList(new LambdaQueryWrapper<AssetStockInItemPO>()
                .eq(AssetStockInItemPO::getTenantId, tenantId)
                .eq(AssetStockInItemPO::getDelFlag, "0")
                .eq(AssetStockInItemPO::getStockInId, stockInId)
                ), AssetStockInItem.class);
    }

}
