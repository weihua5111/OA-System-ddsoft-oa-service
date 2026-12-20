package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.AssetBomItem;
import org.flowengine.asset.domain.model.repository.AssetBomItemRepository;
import org.flowengine.infrastructure.asset.mapper.AssetBomItemMapper;
import org.flowengine.infrastructure.asset.persistence.AssetBomItemPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
@RequiredArgsConstructor
public class AssetBomItemRepositoryImpl implements AssetBomItemRepository {

    private final AssetBomItemMapper mapper;

    @Override
    public AssetBomItem save(AssetBomItem item) {
        AssetBomItemPO po = PoBridge.toPo(item, AssetBomItemPO.class);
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
    public List<AssetBomItem> findByBomId(String tenantId, Long bomId) {
        return PoBridge.toDomains(mapper.selectList(new LambdaQueryWrapper<AssetBomItemPO>()
                .eq(AssetBomItemPO::getTenantId, tenantId)
                .eq(AssetBomItemPO::getDelFlag, "0")
                .eq(AssetBomItemPO::getBomId, bomId)
                .orderByAsc(AssetBomItemPO::getSortOrder)), AssetBomItem.class);
    }

    @Override
    public void logicalDeleteByBomId(String tenantId, Long bomId) {
        // 草稿替换明细：先逻辑删旧行再插新行，旧行留在库里可追溯
        mapper.update(new AssetBomItemPO(), new LambdaUpdateWrapper<AssetBomItemPO>()
                .eq(AssetBomItemPO::getTenantId, tenantId)
                .eq(AssetBomItemPO::getBomId, bomId)
                .eq(AssetBomItemPO::getDelFlag, "0")
                .set(AssetBomItemPO::getDelFlag, "1"));
    }

}
