package org.flowengine.infrastructure.superform.persistence.converter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import org.flowengine.infrastructure.superform.persistence.SuperFormInstanceLogPO;
import org.flowengine.superform.domain.model.entity.SuperFormInstanceLog;

/** SuperFormInstanceLog 领域实体 ↔ 持久化对象转换器（M4 super-form 批：字段集差分=0，含可空 target/detail 列；显示名解析规则留域实体）。 */
public final class SuperFormInstanceLogConverter {

    private SuperFormInstanceLogConverter() {
    }

    public static SuperFormInstanceLog toDomain(SuperFormInstanceLogPO po) {
        if (po == null) {
            return null;
        }
        SuperFormInstanceLog entity = new SuperFormInstanceLog();
        entity.setId(po.getId());
        entity.setInstanceId(po.getInstanceId());
        entity.setAction(po.getAction());
        entity.setTargetType(po.getTargetType());
        entity.setTargetId(po.getTargetId());
        entity.setTargetName(po.getTargetName());
        entity.setDetail(po.getDetail());
        entity.setOperatorId(po.getOperatorId());
        entity.setOperatorName(po.getOperatorName());
        entity.setCreateTime(po.getCreateTime());
        return entity;
    }

    public static SuperFormInstanceLogPO toPO(SuperFormInstanceLog entity) {
        if (entity == null) {
            return null;
        }
        SuperFormInstanceLogPO po = new SuperFormInstanceLogPO();
        po.setId(entity.getId());
        po.setInstanceId(entity.getInstanceId());
        po.setAction(entity.getAction());
        po.setTargetType(entity.getTargetType());
        po.setTargetId(entity.getTargetId());
        po.setTargetName(entity.getTargetName());
        po.setDetail(entity.getDetail());
        po.setOperatorId(entity.getOperatorId());
        po.setOperatorName(entity.getOperatorName());
        po.setCreateTime(entity.getCreateTime());
        return po;
    }

    public static List<SuperFormInstanceLog> toDomainList(List<SuperFormInstanceLogPO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(SuperFormInstanceLogConverter::toDomain)
                .collect(Collectors.toCollection(ArrayList::new));
    }
}
