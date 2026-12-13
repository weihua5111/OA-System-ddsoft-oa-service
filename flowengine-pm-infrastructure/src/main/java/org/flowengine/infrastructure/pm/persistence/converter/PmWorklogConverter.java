package org.flowengine.infrastructure.pm.persistence.converter;

import org.flowengine.infrastructure.pm.persistence.PmWorklogPO;
import org.flowengine.pm.domain.model.entity.PmWorklog;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** PmWorklog 领域实体 ↔ 持久化对象转换器（M4 pm P3：字段集差分=0，含 updateTime/null 语义）。 */
public final class PmWorklogConverter {

    private PmWorklogConverter() {
    }

    public static PmWorklog toDomain(PmWorklogPO po) {
        if (po == null) {
            return null;
        }
        PmWorklog entity = new PmWorklog();
        entity.setId(po.getId());
        entity.setProjectId(po.getProjectId());
        entity.setTaskId(po.getTaskId());
        entity.setUserId(po.getUserId());
        entity.setUserName(po.getUserName());
        entity.setWorkDate(po.getWorkDate());
        entity.setHours(po.getHours());
        entity.setWorkType(po.getWorkType());
        entity.setRemark(po.getRemark());
        entity.setStatus(po.getStatus());
        entity.setApproverId(po.getApproverId());
        entity.setApproverName(po.getApproverName());
        entity.setApprovedAt(po.getApprovedAt());
        entity.setRejectReason(po.getRejectReason());
        entity.setRedFlushOf(po.getRedFlushOf());
        entity.setVersion(po.getVersion());
        entity.setTenantId(po.getTenantId());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        return entity;
    }

    public static PmWorklogPO toPO(PmWorklog entity) {
        if (entity == null) {
            return null;
        }
        PmWorklogPO po = new PmWorklogPO();
        po.setId(entity.getId());
        po.setProjectId(entity.getProjectId());
        po.setTaskId(entity.getTaskId());
        po.setUserId(entity.getUserId());
        po.setUserName(entity.getUserName());
        po.setWorkDate(entity.getWorkDate());
        po.setHours(entity.getHours());
        po.setWorkType(entity.getWorkType());
        po.setRemark(entity.getRemark());
        po.setStatus(entity.getStatus());
        po.setApproverId(entity.getApproverId());
        po.setApproverName(entity.getApproverName());
        po.setApprovedAt(entity.getApprovedAt());
        po.setRejectReason(entity.getRejectReason());
        po.setRedFlushOf(entity.getRedFlushOf());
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
    public static List<PmWorklog> toDomainList(List<PmWorklogPO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(PmWorklogConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
