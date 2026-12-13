package org.flowengine.infrastructure.pm.persistence.converter;

import org.flowengine.infrastructure.pm.persistence.PmCostRecordPO;
import org.flowengine.pm.domain.model.entity.PmCostRecord;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** PmCostRecord 领域实体 ↔ 持久化对象转换器（M4 pm P3：字段集差分=0，含 updateTime/null 语义）。 */
public final class PmCostRecordConverter {

    private PmCostRecordConverter() {
    }

    public static PmCostRecord toDomain(PmCostRecordPO po) {
        if (po == null) {
            return null;
        }
        PmCostRecord entity = new PmCostRecord();
        entity.setId(po.getId());
        entity.setProjectId(po.getProjectId());
        entity.setCostDate(po.getCostDate());
        entity.setSubject(po.getSubject());
        entity.setAmount(po.getAmount());
        entity.setVoucherOssId(po.getVoucherOssId());
        entity.setRemark(po.getRemark());
        entity.setSource(po.getSource());
        entity.setSourceId(po.getSourceId());
        entity.setTenantId(po.getTenantId());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        return entity;
    }

    public static PmCostRecordPO toPO(PmCostRecord entity) {
        if (entity == null) {
            return null;
        }
        PmCostRecordPO po = new PmCostRecordPO();
        po.setId(entity.getId());
        po.setProjectId(entity.getProjectId());
        po.setCostDate(entity.getCostDate());
        po.setSubject(entity.getSubject());
        po.setAmount(entity.getAmount());
        po.setVoucherOssId(entity.getVoucherOssId());
        po.setRemark(entity.getRemark());
        po.setSource(entity.getSource());
        po.setSourceId(entity.getSourceId());
        po.setTenantId(entity.getTenantId());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        po.setDelFlag(entity.getDelFlag());
        return po;
    }

    /** 列表转换保持可变 ArrayList（口径与 Mapper 直返一致），null 返回空列表 */
    public static List<PmCostRecord> toDomainList(List<PmCostRecordPO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(PmCostRecordConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
