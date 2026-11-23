package org.flowengine.crm.infrastructure.persistence.converter;

import org.flowengine.crm.domain.entity.FeCrmTaskComment;
import org.flowengine.crm.infrastructure.persistence.FeCrmTaskCommentPO;

import java.util.List;

/**
 * 20261123-chenweihua
 * FeCrmTaskComment 领域实体 ↔ 持久化对象转换器（规范 §1.1：映射落在 infrastructure 侧）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 * 展示字段（likeNum / isZan / replyChildren）不落库，由应用层批量装配。
 */
public final class FeCrmTaskCommentConverter {

    private FeCrmTaskCommentConverter() {
    }

    public static FeCrmTaskComment toDomain(FeCrmTaskCommentPO po) {
        if (po == null) {
            return null;
        }
        FeCrmTaskComment entity = new FeCrmTaskComment();
        entity.setId(po.getId());
        entity.setTaskId(po.getTaskId());
        entity.setReplyId(po.getReplyId());
        entity.setUserId(po.getUserId());
        entity.setUserName(po.getUserName());
        entity.setContent(po.getContent());
        entity.setFileUrls(po.getFileUrls());
        entity.setTopFlag(po.getTopFlag());
        entity.setEliteFlag(po.getEliteFlag());
        entity.setIsAcception(po.getIsAcception());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static List<FeCrmTaskComment> toDomainList(List<FeCrmTaskCommentPO> poList) {
        if (poList == null) {
            return List.of();
        }
        return poList.stream().map(FeCrmTaskCommentConverter::toDomain).toList();
    }

    public static FeCrmTaskCommentPO toPO(FeCrmTaskComment entity) {
        if (entity == null) {
            return null;
        }
        FeCrmTaskCommentPO po = new FeCrmTaskCommentPO();
        po.setId(entity.getId());
        po.setTaskId(entity.getTaskId());
        po.setReplyId(entity.getReplyId());
        po.setUserId(entity.getUserId());
        po.setUserName(entity.getUserName());
        po.setContent(entity.getContent());
        po.setFileUrls(entity.getFileUrls());
        po.setTopFlag(entity.getTopFlag());
        po.setEliteFlag(entity.getEliteFlag());
        po.setIsAcception(entity.getIsAcception());
        po.setDelFlag(entity.getDelFlag());
        po.setTenantId(entity.getTenantId());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}