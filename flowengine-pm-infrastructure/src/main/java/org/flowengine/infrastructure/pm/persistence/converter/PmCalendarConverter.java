package org.flowengine.infrastructure.pm.persistence.converter;

import org.flowengine.infrastructure.pm.persistence.PmCalendarPO;
import org.flowengine.pm.domain.model.entity.PmCalendar;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** PmCalendar 领域实体 ↔ 持久化对象转换器（M4 pm P2：字段集差分=0，含 updateTime/null 语义；无 delFlag）。 */
public final class PmCalendarConverter {

    private PmCalendarConverter() {
    }

    public static PmCalendar toDomain(PmCalendarPO po) {
        if (po == null) {
            return null;
        }
        PmCalendar entity = new PmCalendar();
        entity.setId(po.getId());
        entity.setCalDate(po.getCalDate());
        entity.setDayType(po.getDayType());
        entity.setRemark(po.getRemark());
        entity.setTenantId(po.getTenantId());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static PmCalendarPO toPO(PmCalendar entity) {
        if (entity == null) {
            return null;
        }
        PmCalendarPO po = new PmCalendarPO();
        po.setId(entity.getId());
        po.setCalDate(entity.getCalDate());
        po.setDayType(entity.getDayType());
        po.setRemark(entity.getRemark());
        po.setTenantId(entity.getTenantId());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }

    /** 列表转换保持可变 ArrayList（口径与 Mapper 直返一致），null 返回空列表 */
    public static List<PmCalendar> toDomainList(List<PmCalendarPO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(PmCalendarConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
