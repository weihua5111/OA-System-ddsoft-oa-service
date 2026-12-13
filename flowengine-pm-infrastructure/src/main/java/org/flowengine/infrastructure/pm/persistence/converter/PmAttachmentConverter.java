package org.flowengine.infrastructure.pm.persistence.converter;

import org.flowengine.infrastructure.pm.persistence.PmAttachmentPO;
import org.flowengine.pm.domain.model.entity.PmAttachment;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** PmAttachment 领域实体 ↔ 持久化对象转换器（M4 pm P2：字段集差分=0，含 fileHref/updateTime/null 语义）。 */
public final class PmAttachmentConverter {

    private PmAttachmentConverter() {
    }

    public static PmAttachment toDomain(PmAttachmentPO po) {
        if (po == null) {
            return null;
        }
        PmAttachment entity = new PmAttachment();
        entity.setId(po.getId());
        entity.setProjectId(po.getProjectId());
        entity.setTargetType(po.getTargetType());
        entity.setTargetId(po.getTargetId());
        entity.setOssId(po.getOssId());
        entity.setFileHref(po.getFileHref());
        entity.setFileName(po.getFileName());
        entity.setFileSize(po.getFileSize());
        entity.setUploaderId(po.getUploaderId());
        entity.setUploaderName(po.getUploaderName());
        entity.setTenantId(po.getTenantId());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        return entity;
    }

    public static PmAttachmentPO toPO(PmAttachment entity) {
        if (entity == null) {
            return null;
        }
        PmAttachmentPO po = new PmAttachmentPO();
        po.setId(entity.getId());
        po.setProjectId(entity.getProjectId());
        po.setTargetType(entity.getTargetType());
        po.setTargetId(entity.getTargetId());
        po.setOssId(entity.getOssId());
        po.setFileHref(entity.getFileHref());
        po.setFileName(entity.getFileName());
        po.setFileSize(entity.getFileSize());
        po.setUploaderId(entity.getUploaderId());
        po.setUploaderName(entity.getUploaderName());
        po.setTenantId(entity.getTenantId());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        po.setDelFlag(entity.getDelFlag());
        return po;
    }

    /** 列表转换保持可变 ArrayList（口径与 Mapper 直返一致），null 返回空列表 */
    public static List<PmAttachment> toDomainList(List<PmAttachmentPO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(PmAttachmentConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
