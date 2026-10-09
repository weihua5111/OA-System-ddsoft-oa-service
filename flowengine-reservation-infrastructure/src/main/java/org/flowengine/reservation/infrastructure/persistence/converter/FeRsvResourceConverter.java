package org.flowengine.reservation.infrastructure.persistence.converter;

import org.flowengine.reservation.domain.entity.FeRsvResource;
import org.flowengine.reservation.infrastructure.persistence.FeRsvResourcePO;

/**
 * 20261009-chenweihua
 * FeRsvResource 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeRsvResourceConverter {

    private FeRsvResourceConverter() {
    }

    public static FeRsvResource toDomain(FeRsvResourcePO po) {
        if (po == null) {
            return null;
        }
        FeRsvResource entity = new FeRsvResource();
        entity.setId(po.getId());
        entity.setServiceId(po.getServiceId());
        entity.setResourceType(po.getResourceType());
        entity.setResourceKind(po.getResourceKind());
        entity.setRefType(po.getRefType());
        entity.setRefId(po.getRefId());
        entity.setUserId(po.getUserId());
        entity.setName(po.getName());
        entity.setCode(po.getCode());
        entity.setTitle(po.getTitle());
        entity.setAvatar(po.getAvatar());
        entity.setIntro(po.getIntro());
        entity.setDeptId(po.getDeptId());
        entity.setLocation(po.getLocation());
        entity.setCapacity(po.getCapacity());
        entity.setDailyQuota(po.getDailyQuota());
        entity.setTags(po.getTags());
        entity.setStatus(po.getStatus());
        entity.setSort(po.getSort());
        entity.setDelFlag(po.getDelFlag());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeRsvResourcePO toPO(FeRsvResource entity) {
        if (entity == null) {
            return null;
        }
        FeRsvResourcePO po = new FeRsvResourcePO();
        po.setId(entity.getId());
        po.setServiceId(entity.getServiceId());
        po.setResourceType(entity.getResourceType());
        po.setResourceKind(entity.getResourceKind());
        po.setRefType(entity.getRefType());
        po.setRefId(entity.getRefId());
        po.setUserId(entity.getUserId());
        po.setName(entity.getName());
        po.setCode(entity.getCode());
        po.setTitle(entity.getTitle());
        po.setAvatar(entity.getAvatar());
        po.setIntro(entity.getIntro());
        po.setDeptId(entity.getDeptId());
        po.setLocation(entity.getLocation());
        po.setCapacity(entity.getCapacity());
        po.setDailyQuota(entity.getDailyQuota());
        po.setTags(entity.getTags());
        po.setStatus(entity.getStatus());
        po.setSort(entity.getSort());
        po.setDelFlag(entity.getDelFlag());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}
