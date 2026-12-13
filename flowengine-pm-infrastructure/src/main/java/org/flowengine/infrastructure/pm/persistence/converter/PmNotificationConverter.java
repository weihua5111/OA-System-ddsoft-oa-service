package org.flowengine.infrastructure.pm.persistence.converter;

import org.flowengine.infrastructure.pm.persistence.PmNotificationPO;
import org.flowengine.pm.domain.model.entity.PmNotification;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** PmNotification 领域实体 ↔ 持久化对象转换器（M4 pm P2b：字段集差分=0，含 updateTime/null 语义）。 */
public final class PmNotificationConverter {

    private PmNotificationConverter() {
    }

    public static PmNotification toDomain(PmNotificationPO po) {
        if (po == null) {
            return null;
        }
        PmNotification entity = new PmNotification();
        entity.setId(po.getId());
        entity.setUserId(po.getUserId());
        entity.setProjectId(po.getProjectId());
        entity.setEventType(po.getEventType());
        entity.setTitle(po.getTitle());
        entity.setContent(po.getContent());
        entity.setTargetType(po.getTargetType());
        entity.setTargetId(po.getTargetId());
        entity.setIsRead(po.getIsRead());
        entity.setTenantId(po.getTenantId());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        return entity;
    }

    public static PmNotificationPO toPO(PmNotification entity) {
        if (entity == null) {
            return null;
        }
        PmNotificationPO po = new PmNotificationPO();
        po.setId(entity.getId());
        po.setUserId(entity.getUserId());
        po.setProjectId(entity.getProjectId());
        po.setEventType(entity.getEventType());
        po.setTitle(entity.getTitle());
        po.setContent(entity.getContent());
        po.setTargetType(entity.getTargetType());
        po.setTargetId(entity.getTargetId());
        po.setIsRead(entity.getIsRead());
        po.setTenantId(entity.getTenantId());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        po.setDelFlag(entity.getDelFlag());
        return po;
    }

    /** 列表转换保持可变 ArrayList（口径与 Mapper 直返一致），null 返回空列表 */
    public static List<PmNotification> toDomainList(List<PmNotificationPO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(PmNotificationConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
