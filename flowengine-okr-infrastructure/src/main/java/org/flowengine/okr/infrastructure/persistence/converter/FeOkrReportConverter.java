package org.flowengine.okr.infrastructure.persistence.converter;

import org.flowengine.okr.domain.entity.FeOkrReport;
import org.flowengine.okr.infrastructure.persistence.FeOkrReportPO;

/**
 * 20261110-chenweihua
 * FeOkrReport 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧，领域实体保持纯 POJO）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 * <p>逐字段赋值，漏字段会被 OkrConverterFieldCompletenessTest 的往返比对测红（两侧字段名必须完全一致）。
 */
public final class FeOkrReportConverter {

    private FeOkrReportConverter() {
    }

    public static FeOkrReport toDomain(FeOkrReportPO po) {
        if (po == null) {
            return null;
        }
        FeOkrReport entity = new FeOkrReport();
        entity.setId(po.getId());
        entity.setSourceType(po.getSourceType());
        entity.setSourceId(po.getSourceId());
        entity.setObjectiveId(po.getObjectiveId());
        entity.setCycleId(po.getCycleId());
        entity.setReportType(po.getReportType());
        entity.setPeriodStart(po.getPeriodStart());
        entity.setKeepText(po.getKeepText());
        entity.setProblemText(po.getProblemText());
        entity.setTryText(po.getTryText());
        entity.setUnfinishedText(po.getUnfinishedText());
        entity.setPlanText(po.getPlanText());
        entity.setConfidence(po.getConfidence());
        entity.setStatus(po.getStatus());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setVersion(po.getVersion());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeOkrReportPO toPO(FeOkrReport entity) {
        if (entity == null) {
            return null;
        }
        FeOkrReportPO po = new FeOkrReportPO();
        po.setId(entity.getId());
        po.setSourceType(entity.getSourceType());
        po.setSourceId(entity.getSourceId());
        po.setObjectiveId(entity.getObjectiveId());
        po.setCycleId(entity.getCycleId());
        po.setReportType(entity.getReportType());
        po.setPeriodStart(entity.getPeriodStart());
        po.setKeepText(entity.getKeepText());
        po.setProblemText(entity.getProblemText());
        po.setTryText(entity.getTryText());
        po.setUnfinishedText(entity.getUnfinishedText());
        po.setPlanText(entity.getPlanText());
        po.setConfidence(entity.getConfidence());
        po.setStatus(entity.getStatus());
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
