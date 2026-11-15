package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerQualityCheck;
import org.flowengine.partner.infrastructure.persistence.FePartnerQualityCheckPO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * FePartnerQualityCheck 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 */
public final class FePartnerQualityCheckConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FePartnerQualityCheckConverter() {
    }

    public static FePartnerQualityCheck toDomain(FePartnerQualityCheckPO po) {
        if (po == null) {
            return null;
        }
        FePartnerQualityCheck entity = new FePartnerQualityCheck();
        entity.setId(po.getId());
        entity.setAsnId(po.getAsnId());
        entity.setPoId(po.getPoId());
        entity.setPartnerId(po.getPartnerId());
        entity.setCheckType(po.getCheckType());
        entity.setResult(po.getResult());
        entity.setInspectedQty(po.getInspectedQty());
        entity.setDefectQty(po.getDefectQty());
        entity.setConclusion(po.getConclusion());
        entity.setInspector(po.getInspector());
        entity.setCheckedAt(po.getCheckedAt() == null ? null : po.getCheckedAt().format(DATE));
        entity.setConcession(po.getConcession());
        entity.setConcessionReason(po.getConcessionReason());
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

    public static FePartnerQualityCheckPO toPO(FePartnerQualityCheck entity) {
        if (entity == null) {
            return null;
        }
        FePartnerQualityCheckPO po = new FePartnerQualityCheckPO();
        po.setId(entity.getId());
        po.setAsnId(entity.getAsnId());
        po.setPoId(entity.getPoId());
        po.setPartnerId(entity.getPartnerId());
        po.setCheckType(entity.getCheckType());
        po.setResult(entity.getResult());
        po.setInspectedQty(entity.getInspectedQty());
        po.setDefectQty(entity.getDefectQty());
        po.setConclusion(entity.getConclusion());
        po.setInspector(entity.getInspector());
        po.setCheckedAt(parseDate(entity.getCheckedAt(), "检验日期"));
        po.setConcession(entity.getConcession());
        po.setConcessionReason(entity.getConcessionReason());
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
