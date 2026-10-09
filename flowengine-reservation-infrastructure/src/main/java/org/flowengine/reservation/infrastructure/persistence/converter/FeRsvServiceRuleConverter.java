package org.flowengine.reservation.infrastructure.persistence.converter;

import org.flowengine.reservation.domain.entity.FeRsvServiceRule;
import org.flowengine.reservation.infrastructure.persistence.FeRsvServiceRulePO;

/**
 * 20261009-chenweihua
 * FeRsvServiceRule 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeRsvServiceRuleConverter {

    private FeRsvServiceRuleConverter() {
    }

    public static FeRsvServiceRule toDomain(FeRsvServiceRulePO po) {
        if (po == null) {
            return null;
        }
        FeRsvServiceRule entity = new FeRsvServiceRule();
        entity.setId(po.getId());
        entity.setServiceId(po.getServiceId());
        entity.setResourceId(po.getResourceId());
        entity.setLeadTimeMin(po.getLeadTimeMin());
        entity.setBookWindowDays(po.getBookWindowDays());
        entity.setCancelBeforeMinutes(po.getCancelBeforeMinutes());
        entity.setAllowCancelAfterStart(po.getAllowCancelAfterStart());
        entity.setAllowReschedule(po.getAllowReschedule());
        entity.setRescheduleFields(po.getRescheduleFields());
        entity.setRescheduleDeadlineMin(po.getRescheduleDeadlineMin());
        entity.setRescheduleLimit(po.getRescheduleLimit());
        entity.setRepeatLimitType(po.getRepeatLimitType());
        entity.setMaxPerUserDay(po.getMaxPerUserDay());
        entity.setMaxPerUserWeek(po.getMaxPerUserWeek());
        entity.setMaxPendingPerUser(po.getMaxPendingPerUser());
        entity.setQuantityMax(po.getQuantityMax());
        entity.setWaitlistEnabled(po.getWaitlistEnabled());
        entity.setWaitlistConfirmMin(po.getWaitlistConfirmMin());
        entity.setOverbookCount(po.getOverbookCount());
        entity.setHoldMinutes(po.getHoldMinutes());
        entity.setCheckinEnabled(po.getCheckinEnabled());
        entity.setCheckinMode(po.getCheckinMode());
        entity.setCheckinBeforeMin(po.getCheckinBeforeMin());
        entity.setCheckinAfterMin(po.getCheckinAfterMin());
        entity.setNoshowLimit(po.getNoshowLimit());
        entity.setNoshowPeriodDays(po.getNoshowPeriodDays());
        entity.setBlacklistDays(po.getBlacklistDays());
        entity.setIsBlacklistEnabled(po.getIsBlacklistEnabled());
        entity.setPassedPolicy(po.getPassedPolicy());
        entity.setGenAheadDays(po.getGenAheadDays());
        entity.setReminderConfig(po.getReminderConfig());
        entity.setDelFlag(po.getDelFlag());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeRsvServiceRulePO toPO(FeRsvServiceRule entity) {
        if (entity == null) {
            return null;
        }
        FeRsvServiceRulePO po = new FeRsvServiceRulePO();
        po.setId(entity.getId());
        po.setServiceId(entity.getServiceId());
        po.setResourceId(entity.getResourceId());
        po.setLeadTimeMin(entity.getLeadTimeMin());
        po.setBookWindowDays(entity.getBookWindowDays());
        po.setCancelBeforeMinutes(entity.getCancelBeforeMinutes());
        po.setAllowCancelAfterStart(entity.getAllowCancelAfterStart());
        po.setAllowReschedule(entity.getAllowReschedule());
        po.setRescheduleFields(entity.getRescheduleFields());
        po.setRescheduleDeadlineMin(entity.getRescheduleDeadlineMin());
        po.setRescheduleLimit(entity.getRescheduleLimit());
        po.setRepeatLimitType(entity.getRepeatLimitType());
        po.setMaxPerUserDay(entity.getMaxPerUserDay());
        po.setMaxPerUserWeek(entity.getMaxPerUserWeek());
        po.setMaxPendingPerUser(entity.getMaxPendingPerUser());
        po.setQuantityMax(entity.getQuantityMax());
        po.setWaitlistEnabled(entity.getWaitlistEnabled());
        po.setWaitlistConfirmMin(entity.getWaitlistConfirmMin());
        po.setOverbookCount(entity.getOverbookCount());
        po.setHoldMinutes(entity.getHoldMinutes());
        po.setCheckinEnabled(entity.getCheckinEnabled());
        po.setCheckinMode(entity.getCheckinMode());
        po.setCheckinBeforeMin(entity.getCheckinBeforeMin());
        po.setCheckinAfterMin(entity.getCheckinAfterMin());
        po.setNoshowLimit(entity.getNoshowLimit());
        po.setNoshowPeriodDays(entity.getNoshowPeriodDays());
        po.setBlacklistDays(entity.getBlacklistDays());
        po.setIsBlacklistEnabled(entity.getIsBlacklistEnabled());
        po.setPassedPolicy(entity.getPassedPolicy());
        po.setGenAheadDays(entity.getGenAheadDays());
        po.setReminderConfig(entity.getReminderConfig());
        po.setDelFlag(entity.getDelFlag());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}
