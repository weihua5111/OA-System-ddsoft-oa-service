package org.flowengine.crm.infrastructure.persistence.converter;

import org.flowengine.crm.domain.entity.FeCrmSchedule;
import org.flowengine.crm.infrastructure.persistence.FeCrmSchedulePO;

import java.time.LocalDateTime;
import java.util.List;

/**
 * FeCrmSchedule 领域实体 ↔ 持久化对象转换器（规范 §1.1：映射落在 infrastructure 侧，领域实体保持纯 POJO）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeCrmScheduleConverter {

    private FeCrmScheduleConverter() {
    }

    public static FeCrmSchedule toDomain(FeCrmSchedulePO po) {
        if (po == null) {
            return null;
        }
        FeCrmSchedule entity = new FeCrmSchedule();
        entity.setId(po.getId());
        entity.setTitle(po.getTitle());
        entity.setScheduleType(po.getScheduleType());
        entity.setStartTime(po.getStartTime());
        entity.setEndTime(po.getEndTime());
        entity.setStatus(po.getStatus());
        entity.setLocation(po.getLocation());
        entity.setContent(po.getContent());
        entity.setRemindType(po.getRemindType());
        entity.setCreatorId(po.getCreatorId());
        entity.setCreatorName(po.getCreatorName());
        entity.setOwnerId(po.getOwnerId());
        entity.setOwnerName(po.getOwnerName());
        entity.setDeptId(po.getDeptId());
        entity.setRemark(po.getRemark());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setVersion(po.getVersion());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static List<FeCrmSchedule> toDomainList(List<FeCrmSchedulePO> poList) {
        if (poList == null) {
            return List.of();
        }
        return poList.stream().map(FeCrmScheduleConverter::toDomain).toList();
    }

    public static FeCrmSchedulePO toPO(FeCrmSchedule entity) {
        if (entity == null) {
            return null;
        }
        FeCrmSchedulePO po = new FeCrmSchedulePO();
        po.setId(entity.getId());
        po.setTitle(entity.getTitle());
        po.setScheduleType(entity.getScheduleType());
        po.setStartTime(entity.getStartTime());
        po.setEndTime(entity.getEndTime());
        po.setStatus(entity.getStatus());
        po.setLocation(entity.getLocation());
        po.setContent(entity.getContent());
        po.setRemindType(entity.getRemindType());
        po.setCreatorId(entity.getCreatorId());
        po.setCreatorName(entity.getCreatorName());
        po.setOwnerId(entity.getOwnerId());
        po.setOwnerName(entity.getOwnerName());
        po.setDeptId(entity.getDeptId());
        po.setRemark(entity.getRemark());
        po.setDelFlag(entity.getDelFlag());
        po.setTenantId(entity.getTenantId());
        po.setVersion(entity.getVersion());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }

    public static List<FeCrmSchedulePO> toPOList(List<FeCrmSchedule> entityList) {
        if (entityList == null) {
            return List.of();
        }
        return entityList.stream().map(FeCrmScheduleConverter::toPO).toList();
    }

    /**
     * 逻辑删除：只置 del_flag，不动其它列。
     * 删除走单列 UPDATE 而不是整行 update ——
     * 整行更新会把并发修改的字段用旧值覆盖回去。
     */
    public static FeCrmSchedulePO toDeletedPO(FeCrmSchedule entity) {
        // 单对象口径：null→null（与 toDomain/toPO 一致；列表版 null→空列表属刻意双口径）
        if (entity == null) {
            return null;
        }
        FeCrmSchedulePO po = new FeCrmSchedulePO();
        po.setId(entity.getId());
        po.setDelFlag("1");
        po.setUpdateTime(LocalDateTime.now());
        return po;
    }
}
