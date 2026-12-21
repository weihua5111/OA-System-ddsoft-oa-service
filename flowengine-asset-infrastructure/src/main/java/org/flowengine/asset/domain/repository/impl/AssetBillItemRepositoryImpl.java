package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.AssetBillItem;
import org.flowengine.asset.domain.model.repository.AssetBillItemRepository;
import org.flowengine.infrastructure.asset.mapper.AssetBillItemMapper;
import org.flowengine.infrastructure.asset.persistence.AssetBillItemPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
@RequiredArgsConstructor
public class AssetBillItemRepositoryImpl implements AssetBillItemRepository {

    private final AssetBillItemMapper mapper;

    @Override
    public AssetBillItem save(AssetBillItem item) {
        AssetBillItemPO po = PoBridge.toPo(item, AssetBillItemPO.class);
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
    public List<AssetBillItem> findByBillId(String tenantId, Long billId) {
        return PoBridge.toDomains(mapper.selectList(new LambdaQueryWrapper<AssetBillItemPO>()
                .eq(AssetBillItemPO::getTenantId, tenantId)
                .eq(AssetBillItemPO::getDelFlag, "0")
                .eq(AssetBillItemPO::getBillId, billId)
                ), AssetBillItem.class);
    }

    /** 20261220-chenweihua：只取 billId，资产详情反查单据只需去重后的主表 ID */
    @Override
    public List<AssetBillItem> findByAssetId(String tenantId, Long assetId) {
        return PoBridge.toDomains(mapper.selectList(new LambdaQueryWrapper<AssetBillItemPO>()
                .select(AssetBillItemPO::getBillId)
                .eq(AssetBillItemPO::getTenantId, tenantId)
                .eq(AssetBillItemPO::getDelFlag, "0")
                .eq(AssetBillItemPO::getAssetId, assetId)
                ), AssetBillItem.class);
    }

}
