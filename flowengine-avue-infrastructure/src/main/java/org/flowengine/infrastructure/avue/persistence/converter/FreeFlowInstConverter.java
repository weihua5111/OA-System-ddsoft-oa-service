package org.flowengine.infrastructure.avue.persistence.converter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import org.flowengine.avue.domain.model.entity.FreeFlowInst;
import org.flowengine.infrastructure.avue.persistence.FreeFlowInstPO;

/** FreeFlowInst 领域实体 ↔ 持久化对象转换器（M4 avue 批：字段集差分=0，含 null 语义；纯规则方法留域实体）。 */
public final class FreeFlowInstConverter {

    private FreeFlowInstConverter() {
    }

    public static FreeFlowInst toDomain(FreeFlowInstPO po) {
        if (po == null) {
            return null;
        }
        FreeFlowInst entity = new FreeFlowInst();
        entity.setId(po.getId());
        entity.setConfigId(po.getConfigId());
        entity.setBizTable(po.getBizTable());
        entity.setBizId(po.getBizId());
        entity.setTitle(po.getTitle());
        entity.setStarter(po.getStarter());
        entity.setStarterName(po.getStarterName());
        entity.setStatus(po.getStatus());
        entity.setCurrentTaskId(po.getCurrentTaskId());
        entity.setSeq(po.getSeq());
        entity.setCreateTime(po.getCreateTime());
        entity.setFinishTime(po.getFinishTime());
        entity.setDelFlag(po.getDelFlag());
        return entity;
    }

    public static FreeFlowInstPO toPO(FreeFlowInst entity) {
        if (entity == null) {
            return null;
        }
        FreeFlowInstPO po = new FreeFlowInstPO();
        po.setId(entity.getId());
        po.setConfigId(entity.getConfigId());
        po.setBizTable(entity.getBizTable());
        po.setBizId(entity.getBizId());
        po.setTitle(entity.getTitle());
        po.setStarter(entity.getStarter());
        po.setStarterName(entity.getStarterName());
        po.setStatus(entity.getStatus());
        po.setCurrentTaskId(entity.getCurrentTaskId());
        po.setSeq(entity.getSeq());
        po.setCreateTime(entity.getCreateTime());
        po.setFinishTime(entity.getFinishTime());
        po.setDelFlag(entity.getDelFlag());
        return po;
    }

    public static List<FreeFlowInst> toDomainList(List<FreeFlowInstPO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(FreeFlowInstConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
