package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerPriceItem;
import org.flowengine.partner.infrastructure.persistence.FePartnerPriceItemPO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * FePartnerPriceItem 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 20261116-chenweihua：日期口径在边界显式转换（契约 yyyy-MM-dd，实体 String，PO LocalDate）；
 * updatedBy/updatedAt ↔ bizUpdatedBy/bizUpdatedAt。
 */
public final class FePartnerPriceItemConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FePartnerPriceItemConverter() {
    }

    public static FePartnerPriceItem toDomain(FePartnerPriceItemPO po) {
        if (po == null) {
            return null;
        }
        FePartnerPriceItem entity = new FePartnerPriceItem();
        entity.setId(po.getId());
        entity.setSku(po.getSku());
        entity.setProduct(po.getProduct());
        entity.setCategory(po.getCategory());
        entity.setStandardPrice(po.getStandardPrice());
        entity.setChannelPrice(po.getChannelPrice());
        entity.setAuthPrice(po.getAuthPrice());
        entity.setPromoPrice(po.getPromoPrice());
        entity.setPromoStart(po.getPromoStart() == null ? null : po.getPromoStart().format(DATE));
        entity.setPromoEnd(po.getPromoEnd() == null ? null : po.getPromoEnd().format(DATE));
        entity.setEffectiveFrom(po.getEffectiveFrom() == null ? null : po.getEffectiveFrom().format(DATE));
        entity.setEffectiveTo(po.getEffectiveTo() == null ? null : po.getEffectiveTo().format(DATE));
        entity.setStatus(po.getStatus());
        entity.setPolicyId(po.getPolicyId());
        entity.setUpdatedBy(po.getBizUpdatedBy());
        entity.setUpdatedAt(po.getBizUpdatedAt());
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

    public static FePartnerPriceItemPO toPO(FePartnerPriceItem entity) {
        if (entity == null) {
            return null;
        }
        FePartnerPriceItemPO po = new FePartnerPriceItemPO();
        po.setId(entity.getId());
        po.setSku(entity.getSku());
        po.setProduct(entity.getProduct());
        po.setCategory(entity.getCategory());
        po.setStandardPrice(entity.getStandardPrice());
        po.setChannelPrice(entity.getChannelPrice());
        po.setAuthPrice(entity.getAuthPrice());
        po.setPromoPrice(entity.getPromoPrice());
        po.setPromoStart(parseDate(entity.getPromoStart(), "促销起始日"));
        po.setPromoEnd(parseDate(entity.getPromoEnd(), "促销结束日"));
        po.setEffectiveFrom(parseDate(entity.getEffectiveFrom(), "价盘生效日"));
        po.setEffectiveTo(parseDate(entity.getEffectiveTo(), "价盘失效日"));
        po.setStatus(entity.getStatus());
        po.setPolicyId(entity.getPolicyId());
        po.setBizUpdatedBy(entity.getUpdatedBy());
        po.setBizUpdatedAt(entity.getUpdatedAt());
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