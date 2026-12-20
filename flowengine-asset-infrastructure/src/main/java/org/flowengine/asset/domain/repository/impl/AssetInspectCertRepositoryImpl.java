package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.AssetInspectCert;
import org.flowengine.asset.domain.model.query.InspectCertQuery;
import org.flowengine.asset.domain.model.repository.AssetInspectCertRepository;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.asset.mapper.AssetInspectCertMapper;
import org.flowengine.infrastructure.asset.persistence.AssetInspectCertPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class AssetInspectCertRepositoryImpl implements AssetInspectCertRepository {

    private final AssetInspectCertMapper mapper;

    @Override
    public AssetInspectCert save(AssetInspectCert entity) {
        AssetInspectCertPO po = PoBridge.toPo(entity, AssetInspectCertPO.class);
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
    public Optional<AssetInspectCert> findById(String tenantId, Long id) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<AssetInspectCertPO>()
                .eq(AssetInspectCertPO::getTenantId, tenantId)
                .eq(AssetInspectCertPO::getDelFlag, "0")
                .eq(AssetInspectCertPO::getId, id)))
                .map(po -> PoBridge.toDomain(po, AssetInspectCert.class));
    }

    @Override
    public List<AssetInspectCert> findByDeviceId(String tenantId, Long deviceId) {
        return PoBridge.toDomains(mapper.selectList(new LambdaQueryWrapper<AssetInspectCertPO>()
                .eq(AssetInspectCertPO::getTenantId, tenantId)
                .eq(AssetInspectCertPO::getDelFlag, "0")
                .eq(AssetInspectCertPO::getDeviceId, deviceId)
                ), AssetInspectCert.class);
    }

    @Override
    public PageResult<AssetInspectCert> selectPage(String tenantId, int pageNum, int pageSize, InspectCertQuery query) {
        LambdaQueryWrapper<AssetInspectCertPO> w = new LambdaQueryWrapper<AssetInspectCertPO>()
                .eq(AssetInspectCertPO::getTenantId, tenantId)
                .eq(AssetInspectCertPO::getDelFlag, "0");
        if (query.deviceId() != null) w.eq(AssetInspectCertPO::getDeviceId, query.deviceId());
        if (query.keyword() != null && !query.keyword().isBlank()) w.like(AssetInspectCertPO::getDeviceNo, query.keyword());
        w.orderByDesc(AssetInspectCertPO::getCreateTime);
        IPage<AssetInspectCertPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(PoBridge.toDomains(page.getRecords(), AssetInspectCert.class),
                page.getTotal(), pageNum, pageSize);
    }
}
