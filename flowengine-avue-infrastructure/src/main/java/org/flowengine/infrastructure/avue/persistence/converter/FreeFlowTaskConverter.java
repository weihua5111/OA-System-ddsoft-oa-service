package org.flowengine.infrastructure.avue.persistence.converter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import org.flowengine.avue.domain.model.entity.FreeFlowTask;
import org.flowengine.infrastructure.avue.persistence.FreeFlowTaskPO;

/** FreeFlowTask 领域实体 ↔ 持久化对象转换器（M4 avue 批：字段集差分=0，含 G5 催办/超时列与 null 语义）。 */
public final class FreeFlowTaskConverter {

    private FreeFlowTaskConverter() {
    }

    public static FreeFlowTask toDomain(FreeFlowTaskPO po) {
        if (po == null) {
            return null;
        }
        FreeFlowTask entity = new FreeFlowTask();
        entity.setId(po.getId());
        entity.setInstId(po.getInstId());
        entity.setSeq(po.getSeq());
        entity.setHandlerId(po.getHandlerId());
        entity.setHandlerName(po.getHandlerName());
        entity.setAction(po.getAction());
        entity.setOpinion(po.getOpinion());
        entity.setAttachJson(po.getAttachJson());
        entity.setReadFlag(po.getReadFlag());
        entity.setUrgeCount(po.getUrgeCount());
        entity.setUrgeTime(po.getUrgeTime());
        entity.setTimeoutHours(po.getTimeoutHours());
        entity.setTimeoutFlag(po.getTimeoutFlag());
        entity.setTimeoutTime(po.getTimeoutTime());
        entity.setCreateTime(po.getCreateTime());
        entity.setFinishTime(po.getFinishTime());
        return entity;
    }

    public static FreeFlowTaskPO toPO(FreeFlowTask entity) {
        if (entity == null) {
            return null;
        }
        FreeFlowTaskPO po = new FreeFlowTaskPO();
        po.setId(entity.getId());
        po.setInstId(entity.getInstId());
        po.setSeq(entity.getSeq());
        po.setHandlerId(entity.getHandlerId());
        po.setHandlerName(entity.getHandlerName());
        po.setAction(entity.getAction());
        po.setOpinion(entity.getOpinion());
        po.setAttachJson(entity.getAttachJson());
        po.setReadFlag(entity.getReadFlag());
        po.setUrgeCount(entity.getUrgeCount());
        po.setUrgeTime(entity.getUrgeTime());
        po.setTimeoutHours(entity.getTimeoutHours());
        po.setTimeoutFlag(entity.getTimeoutFlag());
        po.setTimeoutTime(entity.getTimeoutTime());
        po.setCreateTime(entity.getCreateTime());
        po.setFinishTime(entity.getFinishTime());
        return po;
    }

    public static List<FreeFlowTask> toDomainList(List<FreeFlowTaskPO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(FreeFlowTaskConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
