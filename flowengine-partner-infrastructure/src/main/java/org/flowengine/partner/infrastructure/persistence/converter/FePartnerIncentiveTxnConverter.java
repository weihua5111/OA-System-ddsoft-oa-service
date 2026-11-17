package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerIncentiveTxn;
import org.flowengine.partner.infrastructure.persistence.FePartnerIncentiveTxnPO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * FePartnerIncentiveTxn 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 20261116-chenweihua：txnDate 边界显式转换（契约 yyyy-MM-dd，实体 String，PO LocalDate）。
 */
public final class FePartnerIncentiveTxnConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FePartnerIncentiveTxnConverter() {
    }

    public static FePartnerIncentiveTxn toDomain(FePartnerIncentiveTxnPO po) {
        if (po == null) {
            return null;
        }
        FePartnerIncentiveTxn entity = new FePartnerIncentiveTxn();
        entity.setId(po.getId());
        entity.setPartnerId(po.getPartnerId());
        entity.setTxnType(po.getTxnType());
        entity.setPeriod(po.getPeriod());
        entity.setProduct(po.getProduct());
        entity.setQty(po.getQty());
        entity.setAmount(po.getAmount());
        entity.setSourceDoc(po.getSourceDoc());
        entity.setTxnDate(po.getTxnDate() == null ? null : po.getTxnDate().format(DATE));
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

    public static FePartnerIncentiveTxnPO toPO(FePartnerIncentiveTxn entity) {
        if (entity == null) {
            return null;
        }
        FePartnerIncentiveTxnPO po = new FePartnerIncentiveTxnPO();
        po.setId(entity.getId());
        po.setPartnerId(entity.getPartnerId());
        po.setTxnType(entity.getTxnType());
        po.setPeriod(entity.getPeriod());
        po.setProduct(entity.getProduct());
        po.setQty(entity.getQty());
        po.setAmount(entity.getAmount());
        po.setSourceDoc(entity.getSourceDoc());
        po.setTxnDate(parseDate(entity.getTxnDate(), "交易日期"));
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
