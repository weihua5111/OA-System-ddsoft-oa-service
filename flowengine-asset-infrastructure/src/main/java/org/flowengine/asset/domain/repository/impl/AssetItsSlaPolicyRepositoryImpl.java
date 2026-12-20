package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.AssetItsSlaPolicy;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.asset.domain.model.repository.AssetItsSlaPolicyRepository;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.asset.mapper.AssetItsSlaPolicyMapper;
import org.flowengine.infrastructure.asset.persistence.AssetItsSlaPolicyPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

import org.flowengine.asset.domain.model.query.ItsSlaPolicyQuery;

@Repository
@RequiredArgsConstructor
public class AssetItsSlaPolicyRepositoryImpl implements AssetItsSlaPolicyRepository {

    private final AssetItsSlaPolicyMapper mapper;

    @Override
    public AssetItsSlaPolicy save(AssetItsSlaPolicy entity) {
        AssetItsSlaPolicyPO po = PoBridge.toPo(entity, AssetItsSlaPolicyPO.class);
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
    public Optional<AssetItsSlaPolicy> findById(String tenantId, Long id) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<AssetItsSlaPolicyPO>()
                .eq(AssetItsSlaPolicyPO::getTenantId, tenantId)
                .eq(AssetItsSlaPolicyPO::getDelFlag, "0")
                .eq(AssetItsSlaPolicyPO::getId, id)))
                .map(po -> PoBridge.toDomain(po, AssetItsSlaPolicy.class));
    }
    @Override
    public Optional<AssetItsSlaPolicy> findByName(String tenantId, String policyName) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<AssetItsSlaPolicyPO>()
                .eq(AssetItsSlaPolicyPO::getTenantId, tenantId)
                .eq(AssetItsSlaPolicyPO::getDelFlag, "0")
                .eq(AssetItsSlaPolicyPO::getPolicyName, policyName)))
                .map(po -> PoBridge.toDomain(po, AssetItsSlaPolicy.class));
    }

    @Override
    public PageResult<AssetItsSlaPolicy> selectPage(String tenantId, int pageNum, int pageSize, ItsSlaPolicyQuery query) {
        LambdaQueryWrapper<AssetItsSlaPolicyPO> w = new LambdaQueryWrapper<AssetItsSlaPolicyPO>()
                .eq(AssetItsSlaPolicyPO::getTenantId, tenantId)
                .eq(AssetItsSlaPolicyPO::getDelFlag, "0");
        if (query.keyword() != null && !query.keyword().isBlank()) w.like(AssetItsSlaPolicyPO::getPolicyName, query.keyword());
        if (query.priority() != null && !query.priority().isBlank()) w.eq(AssetItsSlaPolicyPO::getPriority, query.priority());
        if (query.status() != null && !query.status().isBlank()) w.eq(AssetItsSlaPolicyPO::getStatus, query.status());
        w.orderByDesc(AssetItsSlaPolicyPO::getCreateTime);
        IPage<AssetItsSlaPolicyPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(PoBridge.toDomains(page.getRecords(), AssetItsSlaPolicy.class),
                page.getTotal(), pageNum, pageSize);
    }

}
