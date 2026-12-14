package org.flowengine.infrastructure.superform.persistence.converter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import org.flowengine.infrastructure.superform.persistence.SuperFormInstanceRecordPO;
import org.flowengine.superform.domain.model.entity.SuperFormInstanceRecord;

/** SuperFormInstanceRecord 领域实体 ↔ 持久化对象转换器（M4 super-form 批：字段集差分=0，含 null 语义）。 */
public final class SuperFormInstanceRecordConverter {

    private SuperFormInstanceRecordConverter() {
    }

    public static SuperFormInstanceRecord toDomain(SuperFormInstanceRecordPO po) {
        if (po == null) {
            return null;
        }
        SuperFormInstanceRecord entity = new SuperFormInstanceRecord();
        entity.setId(po.getId());
        entity.setInstanceId(po.getInstanceId());
        entity.setBizType(po.getBizType());
        entity.setBizId(po.getBizId());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setDelFlag(po.getDelFlag());
        return entity;
    }

    public static SuperFormInstanceRecordPO toPO(SuperFormInstanceRecord entity) {
        if (entity == null) {
            return null;
        }
        SuperFormInstanceRecordPO po = new SuperFormInstanceRecordPO();
        po.setId(entity.getId());
        po.setInstanceId(entity.getInstanceId());
        po.setBizType(entity.getBizType());
        po.setBizId(entity.getBizId());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setDelFlag(entity.getDelFlag());
        return po;
    }

    public static List<SuperFormInstanceRecord> toDomainList(List<SuperFormInstanceRecordPO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(SuperFormInstanceRecordConverter::toDomain)
                .collect(Collectors.toCollection(ArrayList::new));
    }
}
