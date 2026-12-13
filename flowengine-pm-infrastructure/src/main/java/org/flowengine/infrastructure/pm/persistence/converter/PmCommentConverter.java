package org.flowengine.infrastructure.pm.persistence.converter;

import org.flowengine.infrastructure.pm.persistence.PmCommentPO;
import org.flowengine.pm.domain.model.entity.PmComment;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** PmComment 领域实体 ↔ 持久化对象转换器（M4 pm P2：字段集差分=0，含 updateTime/null 语义）。 */
public final class PmCommentConverter {

    private PmCommentConverter() {
    }

    public static PmComment toDomain(PmCommentPO po) {
        if (po == null) {
            return null;
        }
        PmComment entity = new PmComment();
        entity.setId(po.getId());
        entity.setProjectId(po.getProjectId());
        entity.setTargetType(po.getTargetType());
        entity.setTargetId(po.getTargetId());
        entity.setContent(po.getContent());
        entity.setMentions(po.getMentions());
        entity.setParentId(po.getParentId());
        entity.setCreatorId(po.getCreatorId());
        entity.setCreatorName(po.getCreatorName());
        entity.setTenantId(po.getTenantId());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        return entity;
    }

    public static PmCommentPO toPO(PmComment entity) {
        if (entity == null) {
            return null;
        }
        PmCommentPO po = new PmCommentPO();
        po.setId(entity.getId());
        po.setProjectId(entity.getProjectId());
        po.setTargetType(entity.getTargetType());
        po.setTargetId(entity.getTargetId());
        po.setContent(entity.getContent());
        po.setMentions(entity.getMentions());
        po.setParentId(entity.getParentId());
        po.setCreatorId(entity.getCreatorId());
        po.setCreatorName(entity.getCreatorName());
        po.setTenantId(entity.getTenantId());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        po.setDelFlag(entity.getDelFlag());
        return po;
    }

    /** 列表转换保持可变 ArrayList（口径与 Mapper 直返一致），null 返回空列表 */
    public static List<PmComment> toDomainList(List<PmCommentPO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(PmCommentConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
