package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.*;
import org.flowengine.asset.domain.model.query.*;
import org.flowengine.asset.domain.model.repository.*;

import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.asset.mapper.AssetSpareTxnMapper;
import org.flowengine.infrastructure.asset.persistence.AssetSpareTxnPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class AssetSpareTxnRepositoryImpl implements AssetSpareTxnRepository {

    private final AssetSpareTxnMapper mapper;

    @Override
    public AssetSpareTxn save(AssetSpareTxn entity) {
        AssetSpareTxnPO po = PoBridge.toPo(entity, AssetSpareTxnPO.class);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity;
    }

    @Override
    public PageResult<AssetSpareTxn> findPage(String tenantId, String partCode, int pageNum, int pageSize) {
        LambdaQueryWrapper<AssetSpareTxnPO> w = new LambdaQueryWrapper<AssetSpareTxnPO>()
                .eq(AssetSpareTxnPO::getTenantId, tenantId)
                .eq(AssetSpareTxnPO::getDelFlag, "0")
                .eq(AssetSpareTxnPO::getPartCode, partCode)
                .orderByDesc(AssetSpareTxnPO::getTxnTime);
        IPage<AssetSpareTxnPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(PoBridge.toDomains(page.getRecords(), AssetSpareTxn.class),
                page.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<AssetSpareTxn> findRecent(String tenantId, String partCode, int limit) {
        return PoBridge.toDomains(mapper.selectList(new LambdaQueryWrapper<AssetSpareTxnPO>()
                .eq(AssetSpareTxnPO::getTenantId, tenantId)
                .eq(AssetSpareTxnPO::getDelFlag, "0")
                .eq(AssetSpareTxnPO::getPartCode, partCode)
                .orderByDesc(AssetSpareTxnPO::getTxnTime)
                .last("LIMIT " + Math.max(1, Math.min(limit, 200)))), AssetSpareTxn.class);
    }

}
