package org.flowengine.crm.infrastructure.persistence.converter;

import org.flowengine.crm.domain.entity.FeCrmBlessingHoliday;
import org.flowengine.crm.infrastructure.persistence.FeCrmBlessingHolidayPO;

/**
 * 20261102-chenweihua
 * FeCrmBlessingHoliday 领域实体 ↔ 持久化对象转换器。
 */
public final class FeCrmBlessingHolidayConverter {

    private FeCrmBlessingHolidayConverter() {
    }

    public static FeCrmBlessingHoliday toDomain(FeCrmBlessingHolidayPO po) {
        if (po == null) {
            return null;
        }
        FeCrmBlessingHoliday entity = new FeCrmBlessingHoliday();
        entity.setId(po.getId());
        entity.setHolidayName(po.getHolidayName());
        entity.setDateType(po.getDateType());
        entity.setDateMonth(po.getDateMonth());
        entity.setDateDay(po.getDateDay());
        entity.setDateText(po.getDateText());
        entity.setSmsEnabled(po.getSmsEnabled());
        entity.setSmsContent(po.getSmsContent());
        entity.setEmailEnabled(po.getEmailEnabled());
        entity.setEmailContent(po.getEmailContent());
        entity.setRemark(po.getRemark());
        entity.setSortOrder(po.getSortOrder());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setVersion(po.getVersion());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeCrmBlessingHolidayPO toPO(FeCrmBlessingHoliday entity) {
        if (entity == null) {
            return null;
        }
        FeCrmBlessingHolidayPO po = new FeCrmBlessingHolidayPO();
        po.setId(entity.getId());
        po.setHolidayName(entity.getHolidayName());
        po.setDateType(entity.getDateType());
        po.setDateMonth(entity.getDateMonth());
        po.setDateDay(entity.getDateDay());
        po.setDateText(entity.getDateText());
        po.setSmsEnabled(entity.getSmsEnabled());
        po.setSmsContent(entity.getSmsContent());
        po.setEmailEnabled(entity.getEmailEnabled());
        po.setEmailContent(entity.getEmailContent());
        po.setRemark(entity.getRemark());
        po.setSortOrder(entity.getSortOrder());
        po.setDelFlag(entity.getDelFlag());
        po.setTenantId(entity.getTenantId());
        po.setVersion(entity.getVersion());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}
