package org.flowengine.infrastructure.pm.persistence.converter;

import org.flowengine.infrastructure.pm.persistence.PmDocumentPO;
import org.flowengine.pm.domain.model.entity.PmDocument;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** PmDocument 领域实体 ↔ 持久化对象转换器（M4 pm P2b：字段集差分=0，含 updateTime/null 语义）。 */
public final class PmDocumentConverter {

    private PmDocumentConverter() {
    }

    public static PmDocument toDomain(PmDocumentPO po) {
        if (po == null) {
            return null;
        }
        PmDocument entity = new PmDocument();
        entity.setId(po.getId());
        entity.setProjectId(po.getProjectId());
        entity.setDirId(po.getDirId());
        entity.setName(po.getName());
        entity.setCurrentVersion(po.getCurrentVersion());
        entity.setOssId(po.getOssId());
        entity.setFileName(po.getFileName());
        entity.setFileSize(po.getFileSize());
        entity.setDocType(po.getDocType());
        entity.setTaskId(po.getTaskId());
        entity.setMilestoneId(po.getMilestoneId());
        entity.setAcceptanceStatus(po.getAcceptanceStatus());
        entity.setAcceptorId(po.getAcceptorId());
        entity.setUploaderId(po.getUploaderId());
        entity.setUploaderName(po.getUploaderName());
        entity.setVersion(po.getVersion());
        entity.setTenantId(po.getTenantId());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        return entity;
    }

    public static PmDocumentPO toPO(PmDocument entity) {
        if (entity == null) {
            return null;
        }
        PmDocumentPO po = new PmDocumentPO();
        po.setId(entity.getId());
        po.setProjectId(entity.getProjectId());
        po.setDirId(entity.getDirId());
        po.setName(entity.getName());
        po.setCurrentVersion(entity.getCurrentVersion());
        po.setOssId(entity.getOssId());
        po.setFileName(entity.getFileName());
        po.setFileSize(entity.getFileSize());
        po.setDocType(entity.getDocType());
        po.setTaskId(entity.getTaskId());
        po.setMilestoneId(entity.getMilestoneId());
        po.setAcceptanceStatus(entity.getAcceptanceStatus());
        po.setAcceptorId(entity.getAcceptorId());
        po.setUploaderId(entity.getUploaderId());
        po.setUploaderName(entity.getUploaderName());
        po.setVersion(entity.getVersion());
        po.setTenantId(entity.getTenantId());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        po.setDelFlag(entity.getDelFlag());
        return po;
    }

    /** 列表转换保持可变 ArrayList（口径与 Mapper 直返一致），null 返回空列表 */
    public static List<PmDocument> toDomainList(List<PmDocumentPO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(PmDocumentConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
