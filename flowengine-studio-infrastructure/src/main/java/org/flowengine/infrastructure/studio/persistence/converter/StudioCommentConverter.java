package org.flowengine.infrastructure.studio.persistence.converter;

import org.flowengine.infrastructure.studio.persistence.StudioCommentPO;
import org.flowengine.studio.domain.model.entity.StudioComment;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** StudioComment 领域实体 ↔ 持久化对象转换器（M4 studio B2 批：字段集差分=0，含 updateTime/null 语义）。 */
public final class StudioCommentConverter {

    private StudioCommentConverter() {
    }

    public static StudioComment toDomain(StudioCommentPO po) {
        if (po == null) {
            return null;
        }
        StudioComment entity = new StudioComment();
        entity.setId(po.getId());
        entity.setProjectId(po.getProjectId());
        entity.setPageId(po.getPageId());
        entity.setNodeId(po.getNodeId());
        entity.setPosX(po.getPosX());
        entity.setPosY(po.getPosY());
        entity.setContent(po.getContent());
        entity.setParentId(po.getParentId());
        entity.setResolved(po.getResolved());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        return entity;
    }

    public static StudioCommentPO toPO(StudioComment entity) {
        if (entity == null) {
            return null;
        }
        StudioCommentPO po = new StudioCommentPO();
        po.setId(entity.getId());
        po.setProjectId(entity.getProjectId());
        po.setPageId(entity.getPageId());
        po.setNodeId(entity.getNodeId());
        po.setPosX(entity.getPosX());
        po.setPosY(entity.getPosY());
        po.setContent(entity.getContent());
        po.setParentId(entity.getParentId());
        po.setResolved(entity.getResolved());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        po.setDelFlag(entity.getDelFlag());
        return po;
    }

    /** 列表转换保持可变 ArrayList（口径与 Mapper 直返一致，调用方存在原地排序） */
    public static List<StudioComment> toDomainList(List<StudioCommentPO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(StudioCommentConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
