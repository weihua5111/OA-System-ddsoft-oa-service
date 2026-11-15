package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerDeliveryMilestone;
import org.flowengine.partner.infrastructure.persistence.FePartnerDeliveryMilestonePO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * FePartnerDeliveryMilestone 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 */
public final class FePartnerDeliveryMilestoneConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FePartnerDeliveryMilestoneConverter() {
    }

    public static FePartnerDeliveryMilestone toDomain(FePartnerDeliveryMilestonePO po) {
        if (po == null) {
            return null;
        }
        FePartnerDeliveryMilestone entity = new FePartnerDeliveryMilestone();
        entity.setId(po.getId());
        entity.setPoId(po.getPoId());
        entity.setName(po.getName());
        entity.setPlanDate(po.getPlanDate() == null ? null : po.getPlanDate().format(DATE));
        entity.setActualDate(po.getActualDate() == null ? null : po.getActualDate().format(DATE));
        entity.setStatus(po.getStatus());
        entity.setOwner(po.getOwner());
        entity.setOwnerId(po.getOwnerId());
        entity.setOwnerName(po.getOwnerName());
        entity.setDeptId(po.getDeptId());
        entity.setDeptName(po.getDeptName());
        entity.setVersion(po.getVersion());
        entity.setRemark(po.getRemark());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FePartnerDeliveryMilestonePO toPO(FePartnerDeliveryMilestone entity) {
        if (entity == null) {
            return null;
        }
        FePartnerDeliveryMilestonePO po = new FePartnerDeliveryMilestonePO();
        po.setId(entity.getId());
        po.setPoId(entity.getPoId());
        po.setName(entity.getName());
        po.setPlanDate(parseDate(entity.getPlanDate(), "计划完成日期"));
        po.setActualDate(parseDate(entity.getActualDate(), "实际完成日期"));
        po.setStatus(entity.getStatus());
        po.setOwner(entity.getOwner());
        po.setOwnerId(entity.getOwnerId());
        po.setOwnerName(entity.getOwnerName());
        po.setDeptId(entity.getDeptId());
        po.setDeptName(entity.getDeptName());
        po.setVersion(entity.getVersion());
        po.setRemark(entity.getRemark());
        po.setDelFlag(entity.getDelFlag());
        po.setTenantId(entity.getTenantId());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }

    private static LocalDate parseDate(String value, String label) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim(), DATE);
        } catch (DateTimeParseException e) {
            throw new ServiceException(label + "格式不正确，应为 yyyy-MM-dd");
        }
    }
}
