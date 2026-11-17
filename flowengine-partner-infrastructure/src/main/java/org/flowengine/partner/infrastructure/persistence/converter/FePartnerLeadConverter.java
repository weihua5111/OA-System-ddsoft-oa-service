package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerLead;
import org.flowengine.partner.infrastructure.persistence.FePartnerLeadPO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * FePartnerLead 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 20261116-chenweihua：createdAt 对外 yyyy-MM-dd 文本 ↔ date 列显式转换（A.100.9）。
 */
public final class FePartnerLeadConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FePartnerLeadConverter() {
    }

    public static FePartnerLead toDomain(FePartnerLeadPO po) {
        if (po == null) {
            return null;
        }
        FePartnerLead entity = new FePartnerLead();
        entity.setId(po.getId());
        entity.setLeadNo(po.getLeadNo());
        entity.setCompany(po.getCompany());
        entity.setContact(po.getContact());
        entity.setRegion(po.getRegion());
        entity.setIntentLine(po.getIntentLine());
        entity.setSource(po.getSource());
        entity.setStatus(po.getStatus());
        entity.setCreatedAt(po.getCreatedAt() == null ? null : po.getCreatedAt().format(DATE));
        entity.setConvertedOppId(po.getConvertedOppId());
        entity.setNote(po.getNote());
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

    public static FePartnerLeadPO toPO(FePartnerLead entity) {
        if (entity == null) {
            return null;
        }
        FePartnerLeadPO po = new FePartnerLeadPO();
        po.setId(entity.getId());
        po.setLeadNo(entity.getLeadNo());
        po.setCompany(entity.getCompany());
        po.setContact(entity.getContact());
        po.setRegion(entity.getRegion());
        po.setIntentLine(entity.getIntentLine());
        po.setSource(entity.getSource());
        po.setStatus(entity.getStatus());
        po.setCreatedAt(parseDate(entity.getCreatedAt(), "创建日期"));
        po.setConvertedOppId(entity.getConvertedOppId());
        po.setNote(entity.getNote());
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