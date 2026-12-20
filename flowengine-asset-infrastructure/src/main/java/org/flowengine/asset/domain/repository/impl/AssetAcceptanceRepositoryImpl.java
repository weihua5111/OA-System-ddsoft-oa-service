package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.AssetAcceptance;
import org.flowengine.asset.domain.model.query.AcceptanceQuery;
import org.flowengine.asset.domain.model.repository.AssetAcceptanceRepository;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.asset.mapper.AssetAcceptanceMapper;
import org.flowengine.infrastructure.asset.persistence.AssetAcceptancePO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class AssetAcceptanceRepositoryImpl implements AssetAcceptanceRepository {

    private final AssetAcceptanceMapper mapper;

    @Override
    public AssetAcceptance save(AssetAcceptance entity) {
        AssetAcceptancePO po = PoBridge.toPo(entity, AssetAcceptancePO.class);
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
    public Optional<AssetAcceptance> findById(String tenantId, Long id) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<AssetAcceptancePO>()
                .eq(AssetAcceptancePO::getTenantId, tenantId)
                .eq(AssetAcceptancePO::getDelFlag, "0")
                .eq(AssetAcceptancePO::getId, id)))
                .map(po -> PoBridge.toDomain(po, AssetAcceptance.class));
    }

    @Override
    public Optional<AssetAcceptance> findByAcceptanceNo(String tenantId, String acceptanceNo) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<AssetAcceptancePO>()
                .eq(AssetAcceptancePO::getTenantId, tenantId)
                .eq(AssetAcceptancePO::getDelFlag, "0")
                .eq(AssetAcceptancePO::getAcceptanceNo, acceptanceNo)
                )).map(po -> PoBridge.toDomain(po, AssetAcceptance.class));
    }
    @Override
    public List<AssetAcceptance> findByOrderId(String tenantId, Long orderId) {
        return PoBridge.toDomains(mapper.selectList(new LambdaQueryWrapper<AssetAcceptancePO>()
                .eq(AssetAcceptancePO::getTenantId, tenantId)
                .eq(AssetAcceptancePO::getDelFlag, "0")
                .eq(AssetAcceptancePO::getOrderId, orderId)
                ), AssetAcceptance.class);
    }

    @Override
    public PageResult<AssetAcceptance> selectPage(String tenantId, int pageNum, int pageSize, AcceptanceQuery query) {
        LambdaQueryWrapper<AssetAcceptancePO> w = new LambdaQueryWrapper<AssetAcceptancePO>()
                .eq(AssetAcceptancePO::getTenantId, tenantId)
                .eq(AssetAcceptancePO::getDelFlag, "0");
        if (query.keyword() != null && !query.keyword().isBlank()) w.like(AssetAcceptancePO::getAcceptanceNo, query.keyword());
        if (query.orderId() != null) w.eq(AssetAcceptancePO::getOrderId, query.orderId());
        w.orderByDesc(AssetAcceptancePO::getCreateTime);
        IPage<AssetAcceptancePO> page = mapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(PoBridge.toDomains(page.getRecords(), AssetAcceptance.class),
                page.getTotal(), pageNum, pageSize);
    }
}
