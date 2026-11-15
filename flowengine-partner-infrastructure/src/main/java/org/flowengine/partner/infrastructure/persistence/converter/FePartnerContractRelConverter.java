package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerContractRel;
import org.flowengine.partner.infrastructure.persistence.FePartnerContractRelPO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * 20261115-chenweihua
 * FePartnerContractRel 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 日期 yyyy-MM-dd 边界显式转换；amount BigDecimal 直传；status 中文枚举直传。
 */
public final class FePartnerContractRelConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FePartnerContractRelConverter() {
    }

    public static FePartnerContractRel toDomain(FePartnerContractRelPO po) {
        if (po == null) {
            return null;
        }
        FePartnerContractRel entity = new FePartnerContractRel();
        entity.setId(po.getId());
        entity.setPartnerId(po.getPartnerId());
        entity.setContractNo(po.getContractNo());
        entity.setContractName(po.getContractName());
        entity.setContractType(po.getContractType());
        entity.setAmount(po.getAmount());
        entity.setSignDate(po.getSignDate() == null ? null : po.getSignDate().format(DATE));
        entity.setExpireDate(po.getExpireDate() == null ? null : po.getExpireDate().format(DATE));
        entity.setStatus(po.getStatus());
        entity.setVersion(po.getVersion());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FePartnerContractRelPO toPO(FePartnerContractRel entity) {
        if (entity == null) {
            return null;
        }
        FePartnerContractRelPO po = new FePartnerContractRelPO();
        po.setId(entity.getId());
        po.setPartnerId(entity.getPartnerId());
        po.setContractNo(entity.getContractNo());
        po.setContractName(entity.getContractName());
        po.setContractType(entity.getContractType());
        po.setAmount(entity.getAmount());
        po.setSignDate(parseDate(entity.getSignDate(), "签署日期"));
        po.setExpireDate(parseDate(entity.getExpireDate(), "到期日期"));
        po.setStatus(entity.getStatus());
        po.setVersion(entity.getVersion());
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
