package org.flowengine.reservation.infrastructure.persistence.converter;

import org.flowengine.reservation.domain.entity.FeRsvNotification;
import org.flowengine.reservation.infrastructure.persistence.FeRsvNotificationPO;

/**
 * 20261009-chenweihua
 * FeRsvNotification 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeRsvNotificationConverter {

    private FeRsvNotificationConverter() {
    }

    public static FeRsvNotification toDomain(FeRsvNotificationPO po) {
        if (po == null) {
            return null;
        }
        FeRsvNotification entity = new FeRsvNotification();
        entity.setId(po.getId());
        entity.setOrderId(po.getOrderId());
        entity.setRuleId(po.getRuleId());
        entity.setChannel(po.getChannel());
        entity.setReceiver(po.getReceiver());
        entity.setContentRendered(po.getContentRendered());
        entity.setSendStatus(po.getSendStatus());
        entity.setSendTime(po.getSendTime());
        entity.setFailReason(po.getFailReason());
        entity.setRetryCount(po.getRetryCount());
        entity.setDelFlag(po.getDelFlag());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeRsvNotificationPO toPO(FeRsvNotification entity) {
        if (entity == null) {
            return null;
        }
        FeRsvNotificationPO po = new FeRsvNotificationPO();
        po.setId(entity.getId());
        po.setOrderId(entity.getOrderId());
        po.setRuleId(entity.getRuleId());
        po.setChannel(entity.getChannel());
        po.setReceiver(entity.getReceiver());
        po.setContentRendered(entity.getContentRendered());
        po.setSendStatus(entity.getSendStatus());
        po.setSendTime(entity.getSendTime());
        po.setFailReason(entity.getFailReason());
        po.setRetryCount(entity.getRetryCount());
        po.setDelFlag(entity.getDelFlag());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}
