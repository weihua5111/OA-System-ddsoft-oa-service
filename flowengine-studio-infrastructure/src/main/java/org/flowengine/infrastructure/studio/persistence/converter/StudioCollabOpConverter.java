package org.flowengine.infrastructure.studio.persistence.converter;

import org.flowengine.infrastructure.studio.persistence.StudioCollabOpPO;
import org.flowengine.studio.domain.model.entity.StudioCollabOp;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** StudioCollabOp 领域实体 ↔ 持久化对象转换器（M4 studio B2 批：字段集差分=0，含 updateTime/null 语义）。 */
public final class StudioCollabOpConverter {

    private StudioCollabOpConverter() {
    }

    public static StudioCollabOp toDomain(StudioCollabOpPO po) {
        if (po == null) {
            return null;
        }
        StudioCollabOp entity = new StudioCollabOp();
        entity.setId(po.getId());
        entity.setProjectId(po.getProjectId());
        entity.setSeq(po.getSeq());
        entity.setClientOpId(po.getClientOpId());
        entity.setActorId(po.getActorId());
        entity.setPageId(po.getPageId());
        entity.setKind(po.getKind());
        entity.setPayload(po.getPayload());
        entity.setCreateTime(po.getCreateTime());
        return entity;
    }

    public static StudioCollabOpPO toPO(StudioCollabOp entity) {
        if (entity == null) {
            return null;
        }
        StudioCollabOpPO po = new StudioCollabOpPO();
        po.setId(entity.getId());
        po.setProjectId(entity.getProjectId());
        po.setSeq(entity.getSeq());
        po.setClientOpId(entity.getClientOpId());
        po.setActorId(entity.getActorId());
        po.setPageId(entity.getPageId());
        po.setKind(entity.getKind());
        po.setPayload(entity.getPayload());
        po.setCreateTime(entity.getCreateTime());
        return po;
    }

    /** 列表转换保持可变 ArrayList（口径与 Mapper 直返一致，调用方存在原地排序） */
    public static List<StudioCollabOp> toDomainList(List<StudioCollabOpPO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(StudioCollabOpConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
