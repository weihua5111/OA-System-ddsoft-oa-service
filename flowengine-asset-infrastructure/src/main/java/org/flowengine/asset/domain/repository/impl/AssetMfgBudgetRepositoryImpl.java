package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.AssetMfgBudget;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.asset.domain.model.repository.AssetMfgBudgetRepository;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.asset.mapper.AssetMfgBudgetMapper;
import org.flowengine.infrastructure.asset.persistence.AssetMfgBudgetPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

import org.flowengine.asset.domain.model.query.MfgBudgetQuery;

@Repository
@RequiredArgsConstructor
public class AssetMfgBudgetRepositoryImpl implements AssetMfgBudgetRepository {

    private final AssetMfgBudgetMapper mapper;

    @Override
    public AssetMfgBudget save(AssetMfgBudget entity) {
        AssetMfgBudgetPO po = PoBridge.toPo(entity, AssetMfgBudgetPO.class);
        if (po.getId() == null) {
            // 自定义雪花 ID 显式生成，避免依赖框架隐式填充造成的主键空值。
            po.setId(SnowflakeIdUtils.nextId());
            po.setDelFlag("0");
            if (po.getRevision() == null) po.setRevision(0);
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
    public Optional<AssetMfgBudget> findById(String tenantId, Long id) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<AssetMfgBudgetPO>()
                .eq(AssetMfgBudgetPO::getTenantId, tenantId)
                .eq(AssetMfgBudgetPO::getDelFlag, "0")
                .eq(AssetMfgBudgetPO::getId, id)))
                .map(po -> PoBridge.toDomain(po, AssetMfgBudget.class));
    }
    @Override
    public Optional<AssetMfgBudget> findByCode(String tenantId, String budgetCode) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<AssetMfgBudgetPO>()
                .eq(AssetMfgBudgetPO::getTenantId, tenantId)
                .eq(AssetMfgBudgetPO::getDelFlag, "0")
                .eq(AssetMfgBudgetPO::getBudgetCode, budgetCode)))
                .map(po -> PoBridge.toDomain(po, AssetMfgBudget.class));
    }

    @Override
    public PageResult<AssetMfgBudget> selectPage(String tenantId, int pageNum, int pageSize, MfgBudgetQuery query) {
        LambdaQueryWrapper<AssetMfgBudgetPO> w = new LambdaQueryWrapper<AssetMfgBudgetPO>()
                .eq(AssetMfgBudgetPO::getTenantId, tenantId)
                .eq(AssetMfgBudgetPO::getDelFlag, "0");
        if (query.keyword() != null && !query.keyword().isBlank()) w.like(AssetMfgBudgetPO::getBudgetName, query.keyword());
        if (query.fiscalYear() != null && !query.fiscalYear().isBlank()) w.eq(AssetMfgBudgetPO::getFiscalYear, Integer.valueOf(query.fiscalYear()));
        if (query.status() != null && !query.status().isBlank()) w.eq(AssetMfgBudgetPO::getStatus, query.status());
        w.orderByDesc(AssetMfgBudgetPO::getCreateTime);
        IPage<AssetMfgBudgetPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(PoBridge.toDomains(page.getRecords(), AssetMfgBudget.class),
                page.getTotal(), pageNum, pageSize);
    }

}
