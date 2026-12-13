package org.flowengine.infrastructure.pm.persistence.converter;

import org.flowengine.infrastructure.pm.persistence.PmDocVersionPO;
import org.flowengine.pm.domain.model.entity.PmDocVersion;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** PmDocVersion 领域实体 ↔ 持久化对象转换器（M4 pm P1：字段集差分=0，含 updateTime/null 语义）。 */
public final class PmDocVersionConverter {

    private PmDocVersionConverter() {
    }

    public static PmDocVersion toDomain(PmDocVersionPO po) {
        if (po == null) {
            return null;
        }
        PmDocVersion entity = new PmDocVersion();
        entity.setId(po.getId());
        entity.setDocumentId(po.getDocumentId());
        entity.setVersionNo(po.getVersionNo());
        entity.setOssId(po.getOssId());
        entity.setFileName(po.getFileName());
        entity.setFileSize(po.getFileSize());
        entity.setUploaderId(po.getUploaderId());
        entity.setUploaderName(po.getUploaderName());
        entity.setRemark(po.getRemark());
        entity.setTenantId(po.getTenantId());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        return entity;
    }

    public static PmDocVersionPO toPO(PmDocVersion entity) {
        if (entity == null) {
            return null;
        }
        PmDocVersionPO po = new PmDocVersionPO();
        po.setId(entity.getId());
        po.setDocumentId(entity.getDocumentId());
        po.setVersionNo(entity.getVersionNo());
        po.setOssId(entity.getOssId());
        po.setFileName(entity.getFileName());
        po.setFileSize(entity.getFileSize());
        po.setUploaderId(entity.getUploaderId());
        po.setUploaderName(entity.getUploaderName());
        po.setRemark(entity.getRemark());
        po.setTenantId(entity.getTenantId());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        po.setDelFlag(entity.getDelFlag());
        return po;
    }

    /** 列表转换保持可变 ArrayList（调用方存在原地排序，口径与 Mapper 直返一致） */
    public static List<PmDocVersion> toDomainList(List<PmDocVersionPO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(PmDocVersionConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
