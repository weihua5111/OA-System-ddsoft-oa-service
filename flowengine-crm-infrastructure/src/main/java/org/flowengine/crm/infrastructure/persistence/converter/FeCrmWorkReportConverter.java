package org.flowengine.crm.infrastructure.persistence.converter;

import org.flowengine.crm.domain.entity.FeCrmWorkReport;
import org.flowengine.crm.infrastructure.persistence.FeCrmWorkReportPO;

import java.time.LocalDateTime;
import java.util.List;

/**
 * FeCrmWorkReport 领域实体 ↔ 持久化对象转换器（规范 §1.1：映射落在 infrastructure 侧，领域实体保持纯 POJO）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeCrmWorkReportConverter {

    private FeCrmWorkReportConverter() {
    }

    public static FeCrmWorkReport toDomain(FeCrmWorkReportPO po) {
        if (po == null) {
            return null;
        }
        FeCrmWorkReport entity = new FeCrmWorkReport();
        entity.setId(po.getId());
        entity.setReportNo(po.getReportNo());
        entity.setReportType(po.getReportType());
        entity.setTitle(po.getTitle());
        entity.setContent(po.getContent());
        entity.setWorkSummary(po.getWorkSummary());
        entity.setWorkPlan(po.getWorkPlan());
        entity.setSubmitterId(po.getSubmitterId());
        entity.setSubmitterName(po.getSubmitterName());
        entity.setDeptId(po.getDeptId());
        entity.setRecipientId(po.getRecipientId());
        entity.setRecipientName(po.getRecipientName());
        entity.setSubmitTime(po.getSubmitTime());
        entity.setPeriodStart(po.getPeriodStart());
        entity.setPeriodEnd(po.getPeriodEnd());
        entity.setStatus(po.getStatus());
        entity.setRemark(po.getRemark());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setVersion(po.getVersion());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static List<FeCrmWorkReport> toDomainList(List<FeCrmWorkReportPO> poList) {
        if (poList == null) {
            return List.of();
        }
        return poList.stream().map(FeCrmWorkReportConverter::toDomain).toList();
    }

    public static FeCrmWorkReportPO toPO(FeCrmWorkReport entity) {
        if (entity == null) {
            return null;
        }
        FeCrmWorkReportPO po = new FeCrmWorkReportPO();
        po.setId(entity.getId());
        po.setReportNo(entity.getReportNo());
        po.setReportType(entity.getReportType());
        po.setTitle(entity.getTitle());
        po.setContent(entity.getContent());
        po.setWorkSummary(entity.getWorkSummary());
        po.setWorkPlan(entity.getWorkPlan());
        po.setSubmitterId(entity.getSubmitterId());
        po.setSubmitterName(entity.getSubmitterName());
        po.setDeptId(entity.getDeptId());
        po.setRecipientId(entity.getRecipientId());
        po.setRecipientName(entity.getRecipientName());
        po.setSubmitTime(entity.getSubmitTime());
        po.setPeriodStart(entity.getPeriodStart());
        po.setPeriodEnd(entity.getPeriodEnd());
        po.setStatus(entity.getStatus());
        po.setRemark(entity.getRemark());
        po.setDelFlag(entity.getDelFlag());
        po.setTenantId(entity.getTenantId());
        po.setVersion(entity.getVersion());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }

    public static List<FeCrmWorkReportPO> toPOList(List<FeCrmWorkReport> entityList) {
        if (entityList == null) {
            return List.of();
        }
        return entityList.stream().map(FeCrmWorkReportConverter::toPO).toList();
    }

    /**
     * 逻辑删除：只置 del_flag，不动其它列。
     * 删除走单列 UPDATE 而不是整行 update ——
     * 整行更新会把并发修改的字段用旧值覆盖回去。
     */
    public static FeCrmWorkReportPO toDeletedPO(FeCrmWorkReport entity) {
        // 单对象口径：null→null（与 toDomain/toPO 一致；列表版 null→空列表属刻意双口径）
        if (entity == null) {
            return null;
        }
        FeCrmWorkReportPO po = new FeCrmWorkReportPO();
        po.setId(entity.getId());
        po.setDelFlag("1");
        po.setUpdateTime(LocalDateTime.now());
        return po;
    }
}
