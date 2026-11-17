package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.partner.domain.entity.FePartnerPosImport;
import org.flowengine.partner.infrastructure.persistence.FePartnerPosImportPO;

/**
 * FePartnerPosImport 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 20261116-chenweihua：importTime 为 varchar(10) 文本列，直映不转 LocalDate。
 */
public final class FePartnerPosImportConverter {

    private FePartnerPosImportConverter() {
    }

    public static FePartnerPosImport toDomain(FePartnerPosImportPO po) {
        if (po == null) {
            return null;
        }
        FePartnerPosImport entity = new FePartnerPosImport();
        entity.setId(po.getId());
        entity.setPartnerId(po.getPartnerId());
        entity.setPeriod(po.getPeriod());
        entity.setFileName(po.getFileName());
        entity.setTotalRows(po.getTotalRows());
        entity.setSuccessRows(po.getSuccessRows());
        entity.setErrorRows(po.getErrorRows());
        entity.setStatus(po.getStatus());
        entity.setImportTime(po.getImportTime());
        entity.setParseNote(po.getParseNote());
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

    public static FePartnerPosImportPO toPO(FePartnerPosImport entity) {
        if (entity == null) {
            return null;
        }
        FePartnerPosImportPO po = new FePartnerPosImportPO();
        po.setId(entity.getId());
        po.setPartnerId(entity.getPartnerId());
        po.setPeriod(entity.getPeriod());
        po.setFileName(entity.getFileName());
        po.setTotalRows(entity.getTotalRows());
        po.setSuccessRows(entity.getSuccessRows());
        po.setErrorRows(entity.getErrorRows());
        po.setStatus(entity.getStatus());
        po.setImportTime(entity.getImportTime());
        po.setParseNote(entity.getParseNote());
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
}
