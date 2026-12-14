package org.flowengine.infrastructure.superform.persistence.converter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import org.flowengine.superform.domain.model.entity.SuperFormConfig;
import org.flowengine.infrastructure.superform.persistence.SuperFormConfigPO;

/** SuperFormConfig 领域实体 ↔ 持久化对象转换器（M4 super-form 批：字段集差分=0，含 updateTime/null 语义；纯规则方法留域实体）。 */
public final class SuperFormConfigConverter {

    private SuperFormConfigConverter() {
    }

    public static SuperFormConfig toDomain(SuperFormConfigPO po) {
        if (po == null) {
            return null;
        }
        SuperFormConfig entity = new SuperFormConfig();
        entity.setId(po.getId());
        entity.setConfigName(po.getConfigName());
        entity.setMainFormId(po.getMainFormId());
        entity.setTitleField(po.getTitleField());
        entity.setCollapseField(po.getCollapseField());
        entity.setSearchField(po.getSearchField());
        entity.setListField(po.getListField());
        entity.setTableId(po.getTableId());
        entity.setBindBusiness(po.getBindBusiness());
        entity.setShowTitle(po.getShowTitle());
        entity.setCommentEnabled(po.getCommentEnabled());
        entity.setCommentTags(po.getCommentTags());
        entity.setDefaultCollaborator(po.getDefaultCollaborator());
        entity.setDefaultOwner(po.getDefaultOwner());
        entity.setStatus(po.getStatus());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        return entity;
    }

    public static SuperFormConfigPO toPO(SuperFormConfig entity) {
        if (entity == null) {
            return null;
        }
        SuperFormConfigPO po = new SuperFormConfigPO();
        po.setId(entity.getId());
        po.setConfigName(entity.getConfigName());
        po.setMainFormId(entity.getMainFormId());
        po.setTitleField(entity.getTitleField());
        po.setCollapseField(entity.getCollapseField());
        po.setSearchField(entity.getSearchField());
        po.setListField(entity.getListField());
        po.setTableId(entity.getTableId());
        po.setBindBusiness(entity.getBindBusiness());
        po.setShowTitle(entity.getShowTitle());
        po.setCommentEnabled(entity.getCommentEnabled());
        po.setCommentTags(entity.getCommentTags());
        po.setDefaultCollaborator(entity.getDefaultCollaborator());
        po.setDefaultOwner(entity.getDefaultOwner());
        po.setStatus(entity.getStatus());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        po.setDelFlag(entity.getDelFlag());
        return po;
    }

    public static List<SuperFormConfig> toDomainList(List<SuperFormConfigPO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(SuperFormConfigConverter::toDomain)
                .collect(Collectors.toCollection(ArrayList::new));
    }
}
