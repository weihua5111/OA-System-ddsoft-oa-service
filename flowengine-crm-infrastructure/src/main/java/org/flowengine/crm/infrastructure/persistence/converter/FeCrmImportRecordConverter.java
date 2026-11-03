package org.flowengine.crm.infrastructure.persistence.converter;

import org.flowengine.crm.domain.entity.FeCrmImportRecord;
import org.flowengine.crm.infrastructure.persistence.FeCrmImportRecordPO;

/**
 * 20261026-chenweihua
 * FeCrmImportRecord 领域实体 ↔ 持久化对象转换器。
 *
 * <p>规范 R1/R2：映射落在基础设施侧，领域实体保持纯 JavaBean。
 */
public final class FeCrmImportRecordConverter {

    private FeCrmImportRecordConverter() {
    }

    public static FeCrmImportRecord toDomain(FeCrmImportRecordPO po) {
        if (po == null) {
            return null;
        }
        FeCrmImportRecord entity = new FeCrmImportRecord();
        entity.setId(po.getId());
        entity.setModule(po.getModule());
        entity.setFileName(po.getFileName());
        entity.setTotalCount(po.getTotalCount());
        entity.setSuccessCount(po.getSuccessCount());
        entity.setFailCount(po.getFailCount());
        entity.setStatus(po.getStatus());
        entity.setErrorMsg(po.getErrorMsg());
        entity.setTemplateKey(po.getTemplateKey());
        entity.setPreviewPayload(po.getPreviewPayload());
        entity.setErrorDetail(po.getErrorDetail());
        entity.setCreatorId(po.getCreatorId());
        entity.setCreatorName(po.getCreatorName());
        entity.setDeptId(po.getDeptId());
        entity.setImportTime(po.getImportTime());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setVersion(po.getVersion());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeCrmImportRecordPO toPO(FeCrmImportRecord entity) {
        if (entity == null) {
            return null;
        }
        FeCrmImportRecordPO po = new FeCrmImportRecordPO();
        po.setId(entity.getId());
        po.setModule(entity.getModule());
        po.setFileName(entity.getFileName());
        po.setTotalCount(entity.getTotalCount());
        po.setSuccessCount(entity.getSuccessCount());
        po.setFailCount(entity.getFailCount());
        po.setStatus(entity.getStatus());
        po.setErrorMsg(entity.getErrorMsg());
        po.setTemplateKey(entity.getTemplateKey());
        po.setPreviewPayload(entity.getPreviewPayload());
        po.setErrorDetail(entity.getErrorDetail());
        po.setCreatorId(entity.getCreatorId());
        po.setCreatorName(entity.getCreatorName());
        po.setDeptId(entity.getDeptId());
        po.setImportTime(entity.getImportTime());
        po.setDelFlag(entity.getDelFlag());
        po.setTenantId(entity.getTenantId());
        po.setVersion(entity.getVersion());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}
