package org.flowengine.infrastructure.superform.persistence.converter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import org.flowengine.infrastructure.superform.persistence.SuperFormCommentPO;
import org.flowengine.superform.domain.model.entity.SuperFormComment;

/** SuperFormComment 领域实体 ↔ 持久化对象转换器（M4 super-form 批：字段集差分=0，含 null 语义；评论守卫规则留域实体）。 */
public final class SuperFormCommentConverter {

    private SuperFormCommentConverter() {
    }

    public static SuperFormComment toDomain(SuperFormCommentPO po) {
        if (po == null) {
            return null;
        }
        SuperFormComment entity = new SuperFormComment();
        entity.setId(po.getId());
        entity.setInstanceId(po.getInstanceId());
        entity.setContent(po.getContent());
        entity.setMentionIds(po.getMentionIds());
        entity.setMentionNames(po.getMentionNames());
        entity.setAttachments(po.getAttachments());
        entity.setTag(po.getTag());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateName(po.getCreateName());
        entity.setCreateTime(po.getCreateTime());
        entity.setDelFlag(po.getDelFlag());
        return entity;
    }

    public static SuperFormCommentPO toPO(SuperFormComment entity) {
        if (entity == null) {
            return null;
        }
        SuperFormCommentPO po = new SuperFormCommentPO();
        po.setId(entity.getId());
        po.setInstanceId(entity.getInstanceId());
        po.setContent(entity.getContent());
        po.setMentionIds(entity.getMentionIds());
        po.setMentionNames(entity.getMentionNames());
        po.setAttachments(entity.getAttachments());
        po.setTag(entity.getTag());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateName(entity.getCreateName());
        po.setCreateTime(entity.getCreateTime());
        po.setDelFlag(entity.getDelFlag());
        return po;
    }

    public static List<SuperFormComment> toDomainList(List<SuperFormCommentPO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(SuperFormCommentConverter::toDomain)
                .collect(Collectors.toCollection(ArrayList::new));
    }
}
