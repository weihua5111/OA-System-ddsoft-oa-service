package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerRequisition;
import org.flowengine.partner.infrastructure.persistence.FePartnerRequisitionPO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * FePartnerRequisition 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 */
public final class FePartnerRequisitionConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FePartnerRequisitionConverter() {
    }

    public static FePartnerRequisition toDomain(FePartnerRequisitionPO po) {
        if (po == null) {
            return null;
        }
        FePartnerRequisition entity = new FePartnerRequisition();
        entity.setId(po.getId());
        entity.setReqNo(po.getReqNo());
        entity.setDept(po.getDept());
        entity.setMaterial(po.getMaterial());
        entity.setQty(po.getQty());
        entity.setBudget(po.getBudget());
        entity.setNeedDate(formatDate(po.getNeedDate()));
        entity.setStatus(po.getStatus());
        entity.setRequester(po.getRequester());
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

    public static FePartnerRequisitionPO toPO(FePartnerRequisition entity) {
        if (entity == null) {
            return null;
        }
        FePartnerRequisitionPO po = new FePartnerRequisitionPO();
        po.setId(entity.getId());
        po.setReqNo(entity.getReqNo());
        po.setDept(entity.getDept());
        po.setMaterial(entity.getMaterial());
        po.setQty(entity.getQty());
        po.setBudget(entity.getBudget());
        po.setNeedDate(parseDate(entity.getNeedDate(), "需求日期"));
        po.setStatus(entity.getStatus());
        po.setRequester(entity.getRequester());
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

    private static String formatDate(LocalDate value) {
        return value == null ? null : value.format(DATE);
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