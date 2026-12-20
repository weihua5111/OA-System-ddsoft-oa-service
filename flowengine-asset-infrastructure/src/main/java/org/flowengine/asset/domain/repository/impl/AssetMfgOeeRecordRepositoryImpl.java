package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.AssetMfgOeeRecord;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.asset.domain.model.repository.AssetMfgOeeRecordRepository;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.asset.mapper.AssetMfgOeeRecordMapper;
import org.flowengine.infrastructure.asset.persistence.AssetMfgOeeRecordPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

import org.flowengine.asset.domain.model.query.MfgOeeQuery;

@Repository
@RequiredArgsConstructor
public class AssetMfgOeeRecordRepositoryImpl implements AssetMfgOeeRecordRepository {

    private final AssetMfgOeeRecordMapper mapper;

    @Override
    public AssetMfgOeeRecord save(AssetMfgOeeRecord entity) {
        AssetMfgOeeRecordPO po = PoBridge.toPo(entity, AssetMfgOeeRecordPO.class);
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
    public Optional<AssetMfgOeeRecord> findById(String tenantId, Long id) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<AssetMfgOeeRecordPO>()
                .eq(AssetMfgOeeRecordPO::getTenantId, tenantId)
                .eq(AssetMfgOeeRecordPO::getDelFlag, "0")
                .eq(AssetMfgOeeRecordPO::getId, id)))
                .map(po -> PoBridge.toDomain(po, AssetMfgOeeRecord.class));
    }
    @Override
    public Optional<AssetMfgOeeRecord> findByAssetAndDate(String tenantId, Long assetId, java.time.LocalDate statDate) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<AssetMfgOeeRecordPO>()
                .eq(AssetMfgOeeRecordPO::getTenantId, tenantId)
                .eq(AssetMfgOeeRecordPO::getDelFlag, "0")
                .eq(AssetMfgOeeRecordPO::getAssetId, assetId)
                .eq(AssetMfgOeeRecordPO::getStatDate, statDate)))
                .map(po -> PoBridge.toDomain(po, AssetMfgOeeRecord.class));
    }

    @Override
    public List<AssetMfgOeeRecord> findByAssetBetween(String tenantId, Long assetId,
                                                      java.time.LocalDate from, java.time.LocalDate to) {
        return PoBridge.toDomains(mapper.selectList(new LambdaQueryWrapper<AssetMfgOeeRecordPO>()
                .eq(AssetMfgOeeRecordPO::getTenantId, tenantId)
                .eq(AssetMfgOeeRecordPO::getDelFlag, "0")
                .eq(AssetMfgOeeRecordPO::getAssetId, assetId)
                .ge(from != null, AssetMfgOeeRecordPO::getStatDate, from)
                .le(to != null, AssetMfgOeeRecordPO::getStatDate, to)
                .orderByAsc(AssetMfgOeeRecordPO::getStatDate)), AssetMfgOeeRecord.class);
    }

    @Override
    public PageResult<AssetMfgOeeRecord> selectPage(String tenantId, int pageNum, int pageSize, MfgOeeQuery query) {
        LambdaQueryWrapper<AssetMfgOeeRecordPO> w = new LambdaQueryWrapper<AssetMfgOeeRecordPO>()
                .eq(AssetMfgOeeRecordPO::getTenantId, tenantId)
                .eq(AssetMfgOeeRecordPO::getDelFlag, "0");
        if (query.assetId() != null && !query.assetId().isBlank()) w.eq(AssetMfgOeeRecordPO::getAssetId, Long.valueOf(query.assetId()));
        if (query.statDateFrom() != null && !query.statDateFrom().isBlank()) w.ge(AssetMfgOeeRecordPO::getStatDate, java.time.LocalDate.parse(query.statDateFrom()));
        if (query.statDateTo() != null && !query.statDateTo().isBlank()) w.le(AssetMfgOeeRecordPO::getStatDate, java.time.LocalDate.parse(query.statDateTo()));
        w.orderByDesc(AssetMfgOeeRecordPO::getCreateTime);
        IPage<AssetMfgOeeRecordPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(PoBridge.toDomains(page.getRecords(), AssetMfgOeeRecord.class),
                page.getTotal(), pageNum, pageSize);
    }

}
