package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.AssetInspectionRecord;
import org.flowengine.asset.domain.model.query.InspectionRecordQuery;
import org.flowengine.asset.domain.model.repository.AssetInspectionRecordRepository;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.asset.mapper.AssetInspectionRecordMapper;
import org.flowengine.infrastructure.asset.persistence.AssetInspectionRecordPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class AssetInspectionRecordRepositoryImpl implements AssetInspectionRecordRepository {

    private final AssetInspectionRecordMapper mapper;

    @Override
    public AssetInspectionRecord save(AssetInspectionRecord entity) {
        AssetInspectionRecordPO po = PoBridge.toPo(entity, AssetInspectionRecordPO.class);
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
    public Optional<AssetInspectionRecord> findById(String tenantId, Long id) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<AssetInspectionRecordPO>()
                .eq(AssetInspectionRecordPO::getTenantId, tenantId)
                .eq(AssetInspectionRecordPO::getDelFlag, "0")
                .eq(AssetInspectionRecordPO::getId, id)))
                .map(po -> PoBridge.toDomain(po, AssetInspectionRecord.class));
    }

    @Override
    public List<AssetInspectionRecord> findByTaskId(String tenantId, Long taskId) {
        return PoBridge.toDomains(mapper.selectList(new LambdaQueryWrapper<AssetInspectionRecordPO>()
                .eq(AssetInspectionRecordPO::getTenantId, tenantId)
                .eq(AssetInspectionRecordPO::getDelFlag, "0")
                .eq(AssetInspectionRecordPO::getTaskId, taskId)
                ), AssetInspectionRecord.class);
    }
    @Override
    public List<AssetInspectionRecord> findByWorkOrderNo(String tenantId, String workOrderNo) {
        return PoBridge.toDomains(mapper.selectList(new LambdaQueryWrapper<AssetInspectionRecordPO>()
                .eq(AssetInspectionRecordPO::getTenantId, tenantId)
                .eq(AssetInspectionRecordPO::getDelFlag, "0")
                .eq(AssetInspectionRecordPO::getWorkOrderNo, workOrderNo)
                ), AssetInspectionRecord.class);
    }

    @Override
    public PageResult<AssetInspectionRecord> selectPage(String tenantId, int pageNum, int pageSize, InspectionRecordQuery query) {
        LambdaQueryWrapper<AssetInspectionRecordPO> w = new LambdaQueryWrapper<AssetInspectionRecordPO>()
                .eq(AssetInspectionRecordPO::getTenantId, tenantId)
                .eq(AssetInspectionRecordPO::getDelFlag, "0");
        if (query.taskId() != null) w.eq(AssetInspectionRecordPO::getTaskId, query.taskId());
        if (query.result() != null && !query.result().isBlank()) w.eq(AssetInspectionRecordPO::getResult, query.result());
        if (query.keyword() != null && !query.keyword().isBlank()) w.like(AssetInspectionRecordPO::getTaskNo, query.keyword());
        w.orderByDesc(AssetInspectionRecordPO::getCreateTime);
        IPage<AssetInspectionRecordPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(PoBridge.toDomains(page.getRecords(), AssetInspectionRecord.class),
                page.getTotal(), pageNum, pageSize);
    }
}
