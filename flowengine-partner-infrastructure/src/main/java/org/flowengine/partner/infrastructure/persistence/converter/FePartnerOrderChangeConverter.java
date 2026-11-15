package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerOrderChange;
import org.flowengine.partner.infrastructure.persistence.FePartnerOrderChangePO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * FePartnerOrderChange 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * before/after 为 SQL 关键字，PO 列名 before_val/after_val，这里显式映射。
 */
public final class FePartnerOrderChangeConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FePartnerOrderChangeConverter() {
    }

    public static FePartnerOrderChange toDomain(FePartnerOrderChangePO po) {
        if (po == null) {
            return null;
        }
        FePartnerOrderChange entity = new FePartnerOrderChange();
        entity.setId(po.getId());
        entity.setPoId(po.getPoId());
        entity.setType(po.getType());
        entity.setBefore(po.getBeforeVal());
        entity.setAfter(po.getAfterVal());
        entity.setReason(po.getReason());
        entity.setStatus(po.getStatus());
        entity.setApplicant(po.getApplicant());
        entity.setAppliedAt(po.getAppliedAt() == null ? null : po.getAppliedAt().format(DATE));
        entity.setApprover(po.getApprover());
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

    public static FePartnerOrderChangePO toPO(FePartnerOrderChange entity) {
        if (entity == null) {
            return null;
        }
        FePartnerOrderChangePO po = new FePartnerOrderChangePO();
        po.setId(entity.getId());
        po.setPoId(entity.getPoId());
        po.setType(entity.getType());
        po.setBeforeVal(entity.getBefore());
        po.setAfterVal(entity.getAfter());
        po.setReason(entity.getReason());
        po.setStatus(entity.getStatus());
        po.setApplicant(entity.getApplicant());
        po.setAppliedAt(parseDate(entity.getAppliedAt(), "申请日期"));
        po.setApprover(entity.getApprover());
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
