package org.flowengine.infrastructure.pm.persistence.converter;

import org.flowengine.infrastructure.pm.persistence.PmIssuePO;
import org.flowengine.pm.domain.model.entity.PmIssue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** PmIssue 领域实体 ↔ 持久化对象转换器（M4 pm P3：字段集差分=0，含 updateTime/null 语义）。 */
public final class PmIssueConverter {

    private PmIssueConverter() {
    }

    public static PmIssue toDomain(PmIssuePO po) {
        if (po == null) {
            return null;
        }
        PmIssue entity = new PmIssue();
        entity.setId(po.getId());
        entity.setProjectId(po.getProjectId());
        entity.setIssueCode(po.getIssueCode());
        entity.setTitle(po.getTitle());
        entity.setDescription(po.getDescription());
        entity.setIssueType(po.getIssueType());
        entity.setPriority(po.getPriority());
        entity.setReporterId(po.getReporterId());
        entity.setReporterName(po.getReporterName());
        entity.setOwnerId(po.getOwnerId());
        entity.setOwnerName(po.getOwnerName());
        entity.setTargetDate(po.getTargetDate());
        entity.setEscalationPath(po.getEscalationPath());
        entity.setStatus(po.getStatus());
        entity.setRiskId(po.getRiskId());
        entity.setVersion(po.getVersion());
        entity.setTenantId(po.getTenantId());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        return entity;
    }

    public static PmIssuePO toPO(PmIssue entity) {
        if (entity == null) {
            return null;
        }
        PmIssuePO po = new PmIssuePO();
        po.setId(entity.getId());
        po.setProjectId(entity.getProjectId());
        po.setIssueCode(entity.getIssueCode());
        po.setTitle(entity.getTitle());
        po.setDescription(entity.getDescription());
        po.setIssueType(entity.getIssueType());
        po.setPriority(entity.getPriority());
        po.setReporterId(entity.getReporterId());
        po.setReporterName(entity.getReporterName());
        po.setOwnerId(entity.getOwnerId());
        po.setOwnerName(entity.getOwnerName());
        po.setTargetDate(entity.getTargetDate());
        po.setEscalationPath(entity.getEscalationPath());
        po.setStatus(entity.getStatus());
        po.setRiskId(entity.getRiskId());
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
    public static List<PmIssue> toDomainList(List<PmIssuePO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(PmIssueConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
