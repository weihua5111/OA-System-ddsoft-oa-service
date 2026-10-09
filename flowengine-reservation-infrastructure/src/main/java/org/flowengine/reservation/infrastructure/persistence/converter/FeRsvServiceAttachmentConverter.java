package org.flowengine.reservation.infrastructure.persistence.converter;

import org.flowengine.reservation.domain.entity.FeRsvServiceAttachment;
import org.flowengine.reservation.infrastructure.persistence.FeRsvServiceAttachmentPO;

/**
 * 20261009-chenweihua
 * FeRsvServiceAttachment 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeRsvServiceAttachmentConverter {

    private FeRsvServiceAttachmentConverter() {
    }

    public static FeRsvServiceAttachment toDomain(FeRsvServiceAttachmentPO po) {
        if (po == null) {
            return null;
        }
        FeRsvServiceAttachment entity = new FeRsvServiceAttachment();
        entity.setId(po.getId());
        entity.setOrderId(po.getOrderId());
        entity.setBizType(po.getBizType());
        entity.setBizId(po.getBizId());
        entity.setOssId(po.getOssId());
        entity.setFileName(po.getFileName());
        entity.setFileUrl(po.getFileUrl());
        entity.setFileType(po.getFileType());
        entity.setFileSize(po.getFileSize());
        entity.setUploadBy(po.getUploadBy());
        entity.setDelFlag(po.getDelFlag());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeRsvServiceAttachmentPO toPO(FeRsvServiceAttachment entity) {
        if (entity == null) {
            return null;
        }
        FeRsvServiceAttachmentPO po = new FeRsvServiceAttachmentPO();
        po.setId(entity.getId());
        po.setOrderId(entity.getOrderId());
        po.setBizType(entity.getBizType());
        po.setBizId(entity.getBizId());
        po.setOssId(entity.getOssId());
        po.setFileName(entity.getFileName());
        po.setFileUrl(entity.getFileUrl());
        po.setFileType(entity.getFileType());
        po.setFileSize(entity.getFileSize());
        po.setUploadBy(entity.getUploadBy());
        po.setDelFlag(entity.getDelFlag());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}
