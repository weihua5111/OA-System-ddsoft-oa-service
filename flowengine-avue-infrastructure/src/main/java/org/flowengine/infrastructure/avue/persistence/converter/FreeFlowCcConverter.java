package org.flowengine.infrastructure.avue.persistence.converter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import org.flowengine.avue.domain.model.entity.FreeFlowCc;
import org.flowengine.infrastructure.avue.persistence.FreeFlowCcPO;

/** FreeFlowCc 领域实体 ↔ 持久化对象转换器（M4 avue 批：字段集差分=0，含 null 语义）。 */
public final class FreeFlowCcConverter {

    private FreeFlowCcConverter() {
    }

    public static FreeFlowCc toDomain(FreeFlowCcPO po) {
        if (po == null) {
            return null;
        }
        FreeFlowCc entity = new FreeFlowCc();
        entity.setId(po.getId());
        entity.setInstId(po.getInstId());
        entity.setTaskId(po.getTaskId());
        entity.setUserId(po.getUserId());
        entity.setUserName(po.getUserName());
        entity.setReadFlag(po.getReadFlag());
        entity.setCreateTime(po.getCreateTime());
        entity.setDelFlag(po.getDelFlag());
        return entity;
    }

    public static FreeFlowCcPO toPO(FreeFlowCc entity) {
        if (entity == null) {
            return null;
        }
        FreeFlowCcPO po = new FreeFlowCcPO();
        po.setId(entity.getId());
        po.setInstId(entity.getInstId());
        po.setTaskId(entity.getTaskId());
        po.setUserId(entity.getUserId());
        po.setUserName(entity.getUserName());
        po.setReadFlag(entity.getReadFlag());
        po.setCreateTime(entity.getCreateTime());
        po.setDelFlag(entity.getDelFlag());
        return po;
    }

    public static List<FreeFlowCc> toDomainList(List<FreeFlowCcPO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(FreeFlowCcConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
