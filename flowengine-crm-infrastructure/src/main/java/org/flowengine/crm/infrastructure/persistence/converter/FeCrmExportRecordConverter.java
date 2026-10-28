package org.flowengine.crm.infrastructure.persistence.converter;

import org.flowengine.crm.domain.entity.FeCrmExportRecord;
import org.flowengine.crm.infrastructure.persistence.FeCrmExportRecordPO;

/**
 * 20261026-chenweihua
 * FeCrmExportRecord 领域实体 ↔ 持久化对象转换器。
 *
 * <p>规范 R1/R2：映射落在基础设施侧，领域实体保持纯 JavaBean。
 */
public final class FeCrmExportRecordConverter {

    private FeCrmExportRecordConverter() {
    }

    public static FeCrmExportRecord toDomain(FeCrmExportRecordPO po) {
        if (po == null) {
            return null;
        }
        FeCrmExportRecord entity = new FeCrmExportRecord();
        entity.setId(po.getId());
        entity.setModule(po.getModule());
        entity.setFileName(po.getFileName());
        entity.setFileUrl(po.getFileUrl());
        entity.setTotalCount(po.getTotalCount());
        entity.setStatus(po.getStatus());
        entity.setProgress(po.getProgress());
        entity.setErrorMsg(po.getErrorMsg());
        entity.setCreatorId(po.getCreatorId());
        entity.setCreatorName(po.getCreatorName());
        entity.setDeptId(po.getDeptId());
        entity.setExportTime(po.getExportTime());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setVersion(po.getVersion());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeCrmExportRecordPO toPO(FeCrmExportRecord entity) {
        if (entity == null) {
            return null;
        }
        FeCrmExportRecordPO po = new FeCrmExportRecordPO();
        po.setId(entity.getId());
        po.setModule(entity.getModule());
        po.setFileName(entity.getFileName());
        po.setFileUrl(entity.getFileUrl());
        po.setTotalCount(entity.getTotalCount());
        po.setStatus(entity.getStatus());
        po.setProgress(entity.getProgress());
        po.setErrorMsg(entity.getErrorMsg());
        po.setCreatorId(entity.getCreatorId());
        po.setCreatorName(entity.getCreatorName());
        po.setDeptId(entity.getDeptId());
        po.setExportTime(entity.getExportTime());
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
