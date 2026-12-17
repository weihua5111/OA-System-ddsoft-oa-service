package org.flowengine.infrastructure.studio.persistence.converter;

import org.flowengine.infrastructure.studio.persistence.StudioTemplatePO;
import org.flowengine.studio.domain.model.entity.StudioTemplate;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 20261216-chenweihua-StudioTemplate 领域实体 ↔ 持久化对象转换器（字段集与 PO 逐字一致）。
 */
public final class StudioTemplateConverter {

    private StudioTemplateConverter() {
    }

    public static StudioTemplate toDomain(StudioTemplatePO po) {
        if (po == null) {
            return null;
        }
        StudioTemplate entity = new StudioTemplate();
        entity.setId(po.getId());
        entity.setName(po.getName());
        entity.setScope(po.getScope());
        entity.setDescription(po.getDescription());
        entity.setCover(po.getCover());
        entity.setContent(po.getContent());
        entity.setSource(po.getSource());
        entity.setItemId(po.getItemId());
        entity.setVersion(po.getVersion());
        entity.setLatestVersion(po.getLatestVersion());
        entity.setStatus(po.getStatus());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static StudioTemplatePO toPO(StudioTemplate entity) {
        if (entity == null) {
            return null;
        }
        StudioTemplatePO po = new StudioTemplatePO();
        po.setId(entity.getId());
        po.setName(entity.getName());
        po.setScope(entity.getScope());
        po.setDescription(entity.getDescription());
        po.setCover(entity.getCover());
        po.setContent(entity.getContent());
        po.setSource(entity.getSource());
        po.setItemId(entity.getItemId());
        po.setVersion(entity.getVersion());
        po.setLatestVersion(entity.getLatestVersion());
        po.setStatus(entity.getStatus());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }

    public static List<StudioTemplate> toDomainList(List<StudioTemplatePO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(StudioTemplateConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
