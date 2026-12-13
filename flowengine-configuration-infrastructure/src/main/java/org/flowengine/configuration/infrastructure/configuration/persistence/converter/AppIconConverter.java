package org.flowengine.configuration.infrastructure.configuration.persistence.converter;

import org.flowengine.configuration.infrastructure.configuration.persistence.AppIconPO;
import org.flowengine.configuration.domain.model.configuration.entity.AppIcon;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** AppIcon 领域实体 ↔ 持久化对象转换器（M4 configuration 批：字段集差分=0，含 updateTime/null 语义）。 */
public final class AppIconConverter {

    private AppIconConverter() {
    }

    public static AppIcon toDomain(AppIconPO po) {
        if (po == null) {
            return null;
        }
        AppIcon entity = new AppIcon();
        entity.setId(po.getId());
        entity.setName(po.getName());
        entity.setIconUrl(po.getIconUrl());
        entity.setBackgroundColor(po.getBackgroundColor());
        entity.setJumpUrl(po.getJumpUrl());
        entity.setOpenMode(po.getOpenMode());
        entity.setSortOrder(po.getSortOrder());
        entity.setStatus(po.getStatus());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantCode(po.getTenantCode());
        return entity;
    }

    public static AppIconPO toPO(AppIcon entity) {
        if (entity == null) {
            return null;
        }
        AppIconPO po = new AppIconPO();
        po.setId(entity.getId());
        po.setName(entity.getName());
        po.setIconUrl(entity.getIconUrl());
        po.setBackgroundColor(entity.getBackgroundColor());
        po.setJumpUrl(entity.getJumpUrl());
        po.setOpenMode(entity.getOpenMode());
        po.setSortOrder(entity.getSortOrder());
        po.setStatus(entity.getStatus());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        po.setDelFlag(entity.getDelFlag());
        po.setTenantCode(entity.getTenantCode());
        return po;
    }

    /** 落库回填：主键 AUTO 回填与填充策略原先直接作用于实体实例，重挂钩 PO 后逐字段回填保持「save 后即读」语义。 */
    public static void copyBackToDomain(AppIconPO po, AppIcon entity) {
        if (po == null || entity == null) {
            return;
        }
        entity.setId(po.getId());
        entity.setName(po.getName());
        entity.setIconUrl(po.getIconUrl());
        entity.setBackgroundColor(po.getBackgroundColor());
        entity.setJumpUrl(po.getJumpUrl());
        entity.setOpenMode(po.getOpenMode());
        entity.setSortOrder(po.getSortOrder());
        entity.setStatus(po.getStatus());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantCode(po.getTenantCode());
    }

    /** 列表转换保持可变 ArrayList，null 列表返回空列表（口径与 pm P1 转换器一致）。 */
    public static List<AppIcon> toDomainList(List<AppIconPO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(AppIconConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
