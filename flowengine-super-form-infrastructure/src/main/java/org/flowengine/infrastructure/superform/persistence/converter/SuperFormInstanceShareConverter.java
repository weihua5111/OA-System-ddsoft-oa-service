package org.flowengine.infrastructure.superform.persistence.converter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import org.flowengine.infrastructure.superform.persistence.SuperFormInstanceSharePO;
import org.flowengine.superform.domain.model.entity.SuperFormInstanceShare;

/** SuperFormInstanceShare 领域实体 ↔ 持久化对象转换器（M4 super-form 批：字段集差分=0，含 null 语义）。 */
public final class SuperFormInstanceShareConverter {

    private SuperFormInstanceShareConverter() {
    }

    public static SuperFormInstanceShare toDomain(SuperFormInstanceSharePO po) {
        if (po == null) {
            return null;
        }
        SuperFormInstanceShare entity = new SuperFormInstanceShare();
        entity.setId(po.getId());
        entity.setInstanceId(po.getInstanceId());
        entity.setUserId(po.getUserId());
        entity.setSharedBy(po.getSharedBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setDelFlag(po.getDelFlag());
        return entity;
    }

    public static SuperFormInstanceSharePO toPO(SuperFormInstanceShare entity) {
        if (entity == null) {
            return null;
        }
        SuperFormInstanceSharePO po = new SuperFormInstanceSharePO();
        po.setId(entity.getId());
        po.setInstanceId(entity.getInstanceId());
        po.setUserId(entity.getUserId());
        po.setSharedBy(entity.getSharedBy());
        po.setCreateTime(entity.getCreateTime());
        po.setDelFlag(entity.getDelFlag());
        return po;
    }

    public static List<SuperFormInstanceShare> toDomainList(List<SuperFormInstanceSharePO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(SuperFormInstanceShareConverter::toDomain)
                .collect(Collectors.toCollection(ArrayList::new));
    }
}
