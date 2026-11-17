package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerPriceProtection;
import org.flowengine.partner.infrastructure.persistence.FePartnerPriceProtectionPO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * FePartnerPriceProtection 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 20261116-chenweihua：protectFrom/protectTo 边界显式转换（date 列）；applyTime 为文本列直映。
 */
public final class FePartnerPriceProtectionConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FePartnerPriceProtectionConverter() {
    }

    public static FePartnerPriceProtection toDomain(FePartnerPriceProtectionPO po) {
        if (po == null) {
            return null;
        }
        FePartnerPriceProtection entity = new FePartnerPriceProtection();
        entity.setId(po.getId());
        entity.setPartnerId(po.getPartnerId());
        entity.setPeriod(po.getPeriod());
        entity.setSku(po.getSku());
        entity.setProduct(po.getProduct());
        entity.setOrigPrice(po.getOrigPrice());
        entity.setNewPrice(po.getNewPrice());
        entity.setStockQty(po.getStockQty());
        entity.setDiffAmount(po.getDiffAmount());
        entity.setProtectFrom(po.getProtectFrom() == null ? null : po.getProtectFrom().format(DATE));
        entity.setProtectTo(po.getProtectTo() == null ? null : po.getProtectTo().format(DATE));
        entity.setStockScope(po.getStockScope());
        entity.setReason(po.getReason());
        entity.setStatus(po.getStatus());
        entity.setSettleType(po.getSettleType());
        entity.setApplicant(po.getApplicant());
        entity.setApplyTime(po.getApplyTime());
        entity.setOpinion(po.getOpinion());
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

    public static FePartnerPriceProtectionPO toPO(FePartnerPriceProtection entity) {
        if (entity == null) {
            return null;
        }
        FePartnerPriceProtectionPO po = new FePartnerPriceProtectionPO();
        po.setId(entity.getId());
        po.setPartnerId(entity.getPartnerId());
        po.setPeriod(entity.getPeriod());
        po.setSku(entity.getSku());
        po.setProduct(entity.getProduct());
        po.setOrigPrice(entity.getOrigPrice());
        po.setNewPrice(entity.getNewPrice());
        po.setStockQty(entity.getStockQty());
        po.setDiffAmount(entity.getDiffAmount());
        po.setProtectFrom(parseDate(entity.getProtectFrom(), "保护期开始日期"));
        po.setProtectTo(parseDate(entity.getProtectTo(), "保护期结束日期"));
        po.setStockScope(entity.getStockScope());
        po.setReason(entity.getReason());
        po.setStatus(entity.getStatus());
        po.setSettleType(entity.getSettleType());
        po.setApplicant(entity.getApplicant());
        po.setApplyTime(entity.getApplyTime());
        po.setOpinion(entity.getOpinion());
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
