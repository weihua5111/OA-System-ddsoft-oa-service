package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerPriceRebatePolicy;
import org.flowengine.partner.infrastructure.persistence.FePartnerPriceRebatePolicyPO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * FePartnerPriceRebatePolicy 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 20261116-chenweihua：日期口径在边界显式转换（契约 yyyy-MM-dd，实体 String，PO LocalDate）；
 * 实体 start/end ↔ PO policyStart/policyEnd。
 */
public final class FePartnerPriceRebatePolicyConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FePartnerPriceRebatePolicyConverter() {
    }

    public static FePartnerPriceRebatePolicy toDomain(FePartnerPriceRebatePolicyPO po) {
        if (po == null) {
            return null;
        }
        FePartnerPriceRebatePolicy entity = new FePartnerPriceRebatePolicy();
        entity.setId(po.getId());
        entity.setName(po.getName());
        entity.setType(po.getType());
        entity.setRate(po.getRate());
        entity.setBase(po.getBase());
        entity.setStart(po.getPolicyStart() == null ? null : po.getPolicyStart().format(DATE));
        entity.setEnd(po.getPolicyEnd() == null ? null : po.getPolicyEnd().format(DATE));
        entity.setStatus(po.getStatus());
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

    public static FePartnerPriceRebatePolicyPO toPO(FePartnerPriceRebatePolicy entity) {
        if (entity == null) {
            return null;
        }
        FePartnerPriceRebatePolicyPO po = new FePartnerPriceRebatePolicyPO();
        po.setId(entity.getId());
        po.setName(entity.getName());
        po.setType(entity.getType());
        po.setRate(entity.getRate());
        po.setBase(entity.getBase());
        po.setPolicyStart(parseDate(entity.getStart(), "政策起始日"));
        po.setPolicyEnd(parseDate(entity.getEnd(), "政策结束日"));
        po.setStatus(entity.getStatus());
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