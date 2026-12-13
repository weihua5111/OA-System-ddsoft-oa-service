package org.flowengine.configuration.infrastructure.configuration.persistence.converter;

import org.flowengine.configuration.infrastructure.configuration.persistence.IndexSettingPO;
import org.flowengine.configuration.domain.model.configuration.entity.IndexSetting;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** IndexSetting 领域实体 ↔ 持久化对象转换器（M4 configuration 批：字段集差分=0，含 updateTime/null 语义）。 */
public final class IndexSettingConverter {

    private IndexSettingConverter() {
    }

    public static IndexSetting toDomain(IndexSettingPO po) {
        if (po == null) {
            return null;
        }
        IndexSetting entity = new IndexSetting();
        entity.setId(po.getId());
        entity.setLayoutType(po.getLayoutType());
        entity.setTypeValue(po.getTypeValue());
        entity.setContent(po.getContent());
        entity.setThematicType(po.getThematicType());
        entity.setThematicColumn(po.getThematicColumn());
        entity.setThematic(po.getThematic());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantCode(po.getTenantCode());
        return entity;
    }

    public static IndexSettingPO toPO(IndexSetting entity) {
        if (entity == null) {
            return null;
        }
        IndexSettingPO po = new IndexSettingPO();
        po.setId(entity.getId());
        po.setLayoutType(entity.getLayoutType());
        po.setTypeValue(entity.getTypeValue());
        po.setContent(entity.getContent());
        po.setThematicType(entity.getThematicType());
        po.setThematicColumn(entity.getThematicColumn());
        po.setThematic(entity.getThematic());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        po.setDelFlag(entity.getDelFlag());
        po.setTenantCode(entity.getTenantCode());
        return po;
    }

    /** 落库回填：主键 AUTO 回填与填充策略原先直接作用于实体实例，重挂钩 PO 后逐字段回填保持「save 后即读」语义。 */
    public static void copyBackToDomain(IndexSettingPO po, IndexSetting entity) {
        if (po == null || entity == null) {
            return;
        }
        entity.setId(po.getId());
        entity.setLayoutType(po.getLayoutType());
        entity.setTypeValue(po.getTypeValue());
        entity.setContent(po.getContent());
        entity.setThematicType(po.getThematicType());
        entity.setThematicColumn(po.getThematicColumn());
        entity.setThematic(po.getThematic());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantCode(po.getTenantCode());
    }

    /** 列表转换保持可变 ArrayList，null 列表返回空列表（口径与 pm P1 转换器一致）。 */
    public static List<IndexSetting> toDomainList(List<IndexSettingPO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(IndexSettingConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
