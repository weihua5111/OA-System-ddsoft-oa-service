package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.AssetItsSlaRecord;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.asset.domain.model.repository.AssetItsSlaRecordRepository;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.asset.mapper.AssetItsSlaRecordMapper;
import org.flowengine.infrastructure.asset.persistence.AssetItsSlaRecordPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

import org.flowengine.asset.domain.model.query.ItsSlaRecordQuery;

@Repository
@RequiredArgsConstructor
public class AssetItsSlaRecordRepositoryImpl implements AssetItsSlaRecordRepository {

    private final AssetItsSlaRecordMapper mapper;

    @Override
    public AssetItsSlaRecord save(AssetItsSlaRecord entity) {
        AssetItsSlaRecordPO po = PoBridge.toPo(entity, AssetItsSlaRecordPO.class);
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
    public Optional<AssetItsSlaRecord> findById(String tenantId, Long id) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<AssetItsSlaRecordPO>()
                .eq(AssetItsSlaRecordPO::getTenantId, tenantId)
                .eq(AssetItsSlaRecordPO::getDelFlag, "0")
                .eq(AssetItsSlaRecordPO::getId, id)))
                .map(po -> PoBridge.toDomain(po, AssetItsSlaRecord.class));
    }
    @Override
    public List<AssetItsSlaRecord> findRunning(String tenantId) {
        return PoBridge.toDomains(mapper.selectList(new LambdaQueryWrapper<AssetItsSlaRecordPO>()
                .eq(AssetItsSlaRecordPO::getTenantId, tenantId)
                .eq(AssetItsSlaRecordPO::getDelFlag, "0")
                .eq(AssetItsSlaRecordPO::getStatus, "RUNNING")), AssetItsSlaRecord.class);
    }

    @Override
    public PageResult<AssetItsSlaRecord> selectPage(String tenantId, int pageNum, int pageSize, ItsSlaRecordQuery query) {
        LambdaQueryWrapper<AssetItsSlaRecordPO> w = new LambdaQueryWrapper<AssetItsSlaRecordPO>()
                .eq(AssetItsSlaRecordPO::getTenantId, tenantId)
                .eq(AssetItsSlaRecordPO::getDelFlag, "0");
        if (query.bizType() != null && !query.bizType().isBlank()) w.eq(AssetItsSlaRecordPO::getBizType, query.bizType());
        if (query.bizId() != null && !query.bizId().isBlank()) w.eq(AssetItsSlaRecordPO::getBizId, query.bizId());
        if (query.status() != null && !query.status().isBlank()) w.eq(AssetItsSlaRecordPO::getStatus, query.status());
        w.orderByDesc(AssetItsSlaRecordPO::getCreateTime);
        IPage<AssetItsSlaRecordPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(PoBridge.toDomains(page.getRecords(), AssetItsSlaRecord.class),
                page.getTotal(), pageNum, pageSize);
    }

}
