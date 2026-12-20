package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.AssetComplianceDevice;
import org.flowengine.asset.domain.model.query.ComplianceDeviceQuery;
import org.flowengine.asset.domain.model.repository.AssetComplianceDeviceRepository;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.asset.mapper.AssetComplianceDeviceMapper;
import org.flowengine.infrastructure.asset.persistence.AssetComplianceDevicePO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class AssetComplianceDeviceRepositoryImpl implements AssetComplianceDeviceRepository {

    private final AssetComplianceDeviceMapper mapper;

    @Override
    public AssetComplianceDevice save(AssetComplianceDevice entity) {
        AssetComplianceDevicePO po = PoBridge.toPo(entity, AssetComplianceDevicePO.class);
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
    public Optional<AssetComplianceDevice> findById(String tenantId, Long id) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<AssetComplianceDevicePO>()
                .eq(AssetComplianceDevicePO::getTenantId, tenantId)
                .eq(AssetComplianceDevicePO::getDelFlag, "0")
                .eq(AssetComplianceDevicePO::getId, id)))
                .map(po -> PoBridge.toDomain(po, AssetComplianceDevice.class));
    }

    @Override
    public Optional<AssetComplianceDevice> findByDeviceNo(String tenantId, String deviceNo) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<AssetComplianceDevicePO>()
                .eq(AssetComplianceDevicePO::getTenantId, tenantId)
                .eq(AssetComplianceDevicePO::getDelFlag, "0")
                .eq(AssetComplianceDevicePO::getDeviceNo, deviceNo)
                )).map(po -> PoBridge.toDomain(po, AssetComplianceDevice.class));
    }

    @Override
    public List<AssetComplianceDevice> findDueBefore(String tenantId, java.time.LocalDate from, java.time.LocalDate to)
    {
return PoBridge.toDomains(mapper.selectList(new LambdaQueryWrapper<AssetComplianceDevicePO>()
                .eq(AssetComplianceDevicePO::getTenantId, tenantId)
                .eq(AssetComplianceDevicePO::getDelFlag, "0")
                .eq(AssetComplianceDevicePO::getStatus, "ACTIVE")
                .ge(AssetComplianceDevicePO::getNextVerifyDate, from)
                .le(AssetComplianceDevicePO::getNextVerifyDate, to)
                .orderByAsc(AssetComplianceDevicePO::getNextVerifyDate)), AssetComplianceDevice.class);
    }

    @Override
    public PageResult<AssetComplianceDevice> selectPage(String tenantId, int pageNum, int pageSize, ComplianceDeviceQuery query) {
        LambdaQueryWrapper<AssetComplianceDevicePO> w = new LambdaQueryWrapper<AssetComplianceDevicePO>()
                .eq(AssetComplianceDevicePO::getTenantId, tenantId)
                .eq(AssetComplianceDevicePO::getDelFlag, "0");
        if (query.keyword() != null && !query.keyword().isBlank()) w.like(AssetComplianceDevicePO::getDeviceNo, query.keyword());
        if (query.deviceType() != null && !query.deviceType().isBlank()) w.eq(AssetComplianceDevicePO::getDeviceType, query.deviceType());
        if (query.status() != null && !query.status().isBlank()) w.eq(AssetComplianceDevicePO::getStatus, query.status());
        w.orderByDesc(AssetComplianceDevicePO::getCreateTime);
        IPage<AssetComplianceDevicePO> page = mapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(PoBridge.toDomains(page.getRecords(), AssetComplianceDevice.class),
                page.getTotal(), pageNum, pageSize);
    }
}
