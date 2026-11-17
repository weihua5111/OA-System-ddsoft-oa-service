package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerOpportunity;
import org.flowengine.partner.infrastructure.persistence.FePartnerOpportunityPO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * FePartnerOpportunity 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 20261116-chenweihua：createdAt/expectedCloseAt 对外 yyyy-MM-dd 文本 ↔ date 列显式转换（A.100.9）。
 */
public final class FePartnerOpportunityConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FePartnerOpportunityConverter() {
    }

    public static FePartnerOpportunity toDomain(FePartnerOpportunityPO po) {
        if (po == null) {
            return null;
        }
        FePartnerOpportunity entity = new FePartnerOpportunity();
        entity.setId(po.getId());
        entity.setOppNo(po.getOppNo());
        entity.setTitle(po.getTitle());
        entity.setPartnerId(po.getPartnerId());
        entity.setCustomerName(po.getCustomerName());
        entity.setRegion(po.getRegion());
        entity.setLine(po.getLine());
        entity.setExpectedAmount(po.getExpectedAmount());
        entity.setStage(po.getStage());
        entity.setSource(po.getSource());
        entity.setOwner(po.getOwner());
        entity.setCreatedAt(po.getCreatedAt() == null ? null : po.getCreatedAt().format(DATE));
        entity.setExpectedCloseAt(po.getExpectedCloseAt() == null ? null : po.getExpectedCloseAt().format(DATE));
        entity.setCloseNote(po.getCloseNote());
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

    public static FePartnerOpportunityPO toPO(FePartnerOpportunity entity) {
        if (entity == null) {
            return null;
        }
        FePartnerOpportunityPO po = new FePartnerOpportunityPO();
        po.setId(entity.getId());
        po.setOppNo(entity.getOppNo());
        po.setTitle(entity.getTitle());
        po.setPartnerId(entity.getPartnerId());
        po.setCustomerName(entity.getCustomerName());
        po.setRegion(entity.getRegion());
        po.setLine(entity.getLine());
        po.setExpectedAmount(entity.getExpectedAmount());
        po.setStage(entity.getStage());
        po.setSource(entity.getSource());
        po.setOwner(entity.getOwner());
        po.setCreatedAt(parseDate(entity.getCreatedAt(), "创建日期"));
        po.setExpectedCloseAt(parseDate(entity.getExpectedCloseAt(), "预计关闭日期"));
        po.setCloseNote(entity.getCloseNote());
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