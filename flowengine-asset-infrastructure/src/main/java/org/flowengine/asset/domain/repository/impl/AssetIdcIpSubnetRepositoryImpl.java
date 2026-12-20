package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.AssetIdcIpSubnet;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.asset.domain.model.repository.AssetIdcIpSubnetRepository;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.asset.mapper.AssetIdcIpSubnetMapper;
import org.flowengine.infrastructure.asset.persistence.AssetIdcIpSubnetPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

import org.flowengine.asset.domain.model.query.IdcIpSubnetQuery;

@Repository
@RequiredArgsConstructor
public class AssetIdcIpSubnetRepositoryImpl implements AssetIdcIpSubnetRepository {

    private final AssetIdcIpSubnetMapper mapper;

    @Override
    public AssetIdcIpSubnet save(AssetIdcIpSubnet entity) {
        AssetIdcIpSubnetPO po = PoBridge.toPo(entity, AssetIdcIpSubnetPO.class);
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
    public Optional<AssetIdcIpSubnet> findById(String tenantId, Long id) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<AssetIdcIpSubnetPO>()
                .eq(AssetIdcIpSubnetPO::getTenantId, tenantId)
                .eq(AssetIdcIpSubnetPO::getDelFlag, "0")
                .eq(AssetIdcIpSubnetPO::getId, id)))
                .map(po -> PoBridge.toDomain(po, AssetIdcIpSubnet.class));
    }
    @Override
    public Optional<AssetIdcIpSubnet> findByCidr(String tenantId, String cidr) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<AssetIdcIpSubnetPO>()
                .eq(AssetIdcIpSubnetPO::getTenantId, tenantId)
                .eq(AssetIdcIpSubnetPO::getDelFlag, "0")
                .eq(AssetIdcIpSubnetPO::getSubnetCidr, cidr)))
                .map(po -> PoBridge.toDomain(po, AssetIdcIpSubnet.class));
    }

    @Override
    public PageResult<AssetIdcIpSubnet> selectPage(String tenantId, int pageNum, int pageSize, IdcIpSubnetQuery query) {
        LambdaQueryWrapper<AssetIdcIpSubnetPO> w = new LambdaQueryWrapper<AssetIdcIpSubnetPO>()
                .eq(AssetIdcIpSubnetPO::getTenantId, tenantId)
                .eq(AssetIdcIpSubnetPO::getDelFlag, "0");
        if (query.keyword() != null && !query.keyword().isBlank()) w.like(AssetIdcIpSubnetPO::getSubnetCidr, query.keyword());
        if (query.status() != null && !query.status().isBlank()) w.eq(AssetIdcIpSubnetPO::getStatus, query.status());
        w.orderByDesc(AssetIdcIpSubnetPO::getCreateTime);
        IPage<AssetIdcIpSubnetPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(PoBridge.toDomains(page.getRecords(), AssetIdcIpSubnet.class),
                page.getTotal(), pageNum, pageSize);
    }

}
