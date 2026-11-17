package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerMilestone;
import org.flowengine.partner.infrastructure.persistence.FePartnerMilestonePO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * FePartnerMilestone 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 20261116-chenweihua：dueAt/doneAt 对外 yyyy-MM-dd 文本 ↔ date 列显式转换（A.100.9）。
 */
public final class FePartnerMilestoneConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FePartnerMilestoneConverter() {
    }

    public static FePartnerMilestone toDomain(FePartnerMilestonePO po) {
        if (po == null) {
            return null;
        }
        FePartnerMilestone entity = new FePartnerMilestone();
        entity.setId(po.getId());
        entity.setOppId(po.getOppId());
        entity.setName(po.getName());
        entity.setOwner(po.getOwner());
        entity.setDueAt(po.getDueAt() == null ? null : po.getDueAt().format(DATE));
        entity.setStatus(po.getStatus());
        entity.setDoneAt(po.getDoneAt() == null ? null : po.getDoneAt().format(DATE));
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

    public static FePartnerMilestonePO toPO(FePartnerMilestone entity) {
        if (entity == null) {
            return null;
        }
        FePartnerMilestonePO po = new FePartnerMilestonePO();
        po.setId(entity.getId());
        po.setOppId(entity.getOppId());
        po.setName(entity.getName());
        po.setOwner(entity.getOwner());
        po.setDueAt(parseDate(entity.getDueAt(), "截止日期"));
        po.setStatus(entity.getStatus());
        po.setDoneAt(parseDate(entity.getDoneAt(), "完成日期"));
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