package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.DcimFloorplan;
import org.flowengine.asset.domain.model.repository.DcimFloorplanRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.infrastructure.asset.mapper.DcimFloorplanMapper;
import org.flowengine.infrastructure.asset.persistence.DcimFloorplanPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/** 图纸按 (tenant_id, drawing_name) upsert；同名文档沿用 id 与 revision，避免保存一次生成一份副本。 */
@Repository
@RequiredArgsConstructor
public class DcimFloorplanRepositoryImpl implements DcimFloorplanRepository {

    private final DcimFloorplanMapper mapper;

    @Override
    public Optional<DcimFloorplan> findByName(String tenantId, String drawingName) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<DcimFloorplanPO>()
                        .eq(DcimFloorplanPO::getTenantId, tenantId)
                        .eq(DcimFloorplanPO::getDrawingName, drawingName)
                        .eq(DcimFloorplanPO::getDelFlag, "0")))
                .map(po -> PoBridge.toDomain(po, DcimFloorplan.class));
    }

    @Override
    public DcimFloorplan save(DcimFloorplan entity) {
        DcimFloorplanPO po = PoBridge.toPo(entity, DcimFloorplanPO.class);
        if (po.getId() == null) {
            Optional<DcimFloorplanPO> exists = Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<DcimFloorplanPO>()
                    .eq(DcimFloorplanPO::getTenantId, po.getTenantId())
                    .eq(DcimFloorplanPO::getDrawingName, po.getDrawingName())
                    .eq(DcimFloorplanPO::getDelFlag, "0")));
            if (exists.isPresent()) {
                po.setId(exists.get().getId());
                po.setRevision(exists.get().getRevision());
                entity.setId(exists.get().getId());
                entity.setRevision(exists.get().getRevision());
            } else {
                po.setId(SnowflakeIdUtils.nextId());
                po.setDelFlag("0");
                po.setRevision(0);
            }
        }
        if (po.getId() == null) {
            po.setId(SnowflakeIdUtils.nextId());
            po.setDelFlag("0");
            po.setRevision(0);
        }
        int expected = entity.getRevision() == null ? 0 : entity.getRevision();
        if (po.getId() != null && mapper.selectById(po.getId()) != null) {
            if (RevisionWriter.update(mapper, po, expected) == 0) {
                throw new ServiceException("[ASSET_005] 图纸已被他人修改，请刷新后重试");
            }
            entity.setRevision(expected + 1);
        } else {
            mapper.insert(po);
        }
        entity.setId(po.getId());
        return entity;
    }
}
