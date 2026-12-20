package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.AssetIdcIpAddr;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.asset.domain.model.repository.AssetIdcIpAddrRepository;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.asset.mapper.AssetIdcIpAddrMapper;
import org.flowengine.infrastructure.asset.persistence.AssetIdcIpAddrPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

import org.flowengine.asset.domain.model.query.IdcIpAddrQuery;

@Repository
@RequiredArgsConstructor
public class AssetIdcIpAddrRepositoryImpl implements AssetIdcIpAddrRepository {

    private final AssetIdcIpAddrMapper mapper;

    @Override
    public AssetIdcIpAddr save(AssetIdcIpAddr entity) {
        AssetIdcIpAddrPO po = PoBridge.toPo(entity, AssetIdcIpAddrPO.class);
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
    public Optional<AssetIdcIpAddr> findById(String tenantId, Long id) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<AssetIdcIpAddrPO>()
                .eq(AssetIdcIpAddrPO::getTenantId, tenantId)
                .eq(AssetIdcIpAddrPO::getDelFlag, "0")
                .eq(AssetIdcIpAddrPO::getId, id)))
                .map(po -> PoBridge.toDomain(po, AssetIdcIpAddr.class));
    }
    @Override
    public Optional<AssetIdcIpAddr> findByIp(String tenantId, Long subnetId, String ip) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<AssetIdcIpAddrPO>()
                .eq(AssetIdcIpAddrPO::getTenantId, tenantId)
                .eq(AssetIdcIpAddrPO::getDelFlag, "0")
                .eq(AssetIdcIpAddrPO::getSubnetId, subnetId)
                .eq(AssetIdcIpAddrPO::getIp, ip)))
                .map(po -> PoBridge.toDomain(po, AssetIdcIpAddr.class));
    }

    @Override
    public List<AssetIdcIpAddr> findBySubnetId(String tenantId, Long subnetId) {
        return PoBridge.toDomains(mapper.selectList(new LambdaQueryWrapper<AssetIdcIpAddrPO>()
                .eq(AssetIdcIpAddrPO::getTenantId, tenantId)
                .eq(AssetIdcIpAddrPO::getDelFlag, "0")
                .eq(AssetIdcIpAddrPO::getSubnetId, subnetId)), AssetIdcIpAddr.class);
    }

    @Override
    public PageResult<AssetIdcIpAddr> selectPage(String tenantId, int pageNum, int pageSize, IdcIpAddrQuery query) {
        LambdaQueryWrapper<AssetIdcIpAddrPO> w = new LambdaQueryWrapper<AssetIdcIpAddrPO>()
                .eq(AssetIdcIpAddrPO::getTenantId, tenantId)
                .eq(AssetIdcIpAddrPO::getDelFlag, "0");
        if (query.subnetId() != null && !query.subnetId().isBlank()) w.eq(AssetIdcIpAddrPO::getSubnetId, Long.valueOf(query.subnetId()));
        if (query.ip() != null && !query.ip().isBlank()) w.eq(AssetIdcIpAddrPO::getIp, query.ip());
        if (query.status() != null && !query.status().isBlank()) w.eq(AssetIdcIpAddrPO::getStatus, query.status());
        w.orderByDesc(AssetIdcIpAddrPO::getCreateTime);
        IPage<AssetIdcIpAddrPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(PoBridge.toDomains(page.getRecords(), AssetIdcIpAddr.class),
                page.getTotal(), pageNum, pageSize);
    }

}
