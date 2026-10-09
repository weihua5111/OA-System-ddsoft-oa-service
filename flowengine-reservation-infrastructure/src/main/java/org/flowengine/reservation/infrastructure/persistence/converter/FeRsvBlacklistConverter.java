package org.flowengine.reservation.infrastructure.persistence.converter;

import org.flowengine.reservation.domain.entity.FeRsvBlacklist;
import org.flowengine.reservation.infrastructure.persistence.FeRsvBlacklistPO;

/**
 * 20261009-chenweihua
 * FeRsvBlacklist 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeRsvBlacklistConverter {

    private FeRsvBlacklistConverter() {
    }

    public static FeRsvBlacklist toDomain(FeRsvBlacklistPO po) {
        if (po == null) {
            return null;
        }
        FeRsvBlacklist entity = new FeRsvBlacklist();
        entity.setId(po.getId());
        entity.setUserId(po.getUserId());
        entity.setExternalKey(po.getExternalKey());
        entity.setServiceId(po.getServiceId());
        entity.setSource(po.getSource());
        entity.setReasonType(po.getReasonType());
        entity.setNoshowCount(po.getNoshowCount());
        entity.setCancelCount(po.getCancelCount());
        entity.setPunishStart(po.getPunishStart());
        entity.setPunishEnd(po.getPunishEnd());
        entity.setStatus(po.getStatus());
        entity.setUnlockBy(po.getUnlockBy());
        entity.setUnlockTime(po.getUnlockTime());
        entity.setRemark(po.getRemark());
        entity.setDelFlag(po.getDelFlag());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeRsvBlacklistPO toPO(FeRsvBlacklist entity) {
        if (entity == null) {
            return null;
        }
        FeRsvBlacklistPO po = new FeRsvBlacklistPO();
        po.setId(entity.getId());
        po.setUserId(entity.getUserId());
        po.setExternalKey(entity.getExternalKey());
        po.setServiceId(entity.getServiceId());
        po.setSource(entity.getSource());
        po.setReasonType(entity.getReasonType());
        po.setNoshowCount(entity.getNoshowCount());
        po.setCancelCount(entity.getCancelCount());
        po.setPunishStart(entity.getPunishStart());
        po.setPunishEnd(entity.getPunishEnd());
        po.setStatus(entity.getStatus());
        po.setUnlockBy(entity.getUnlockBy());
        po.setUnlockTime(entity.getUnlockTime());
        po.setRemark(entity.getRemark());
        po.setDelFlag(entity.getDelFlag());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}
