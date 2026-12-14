package org.flowengine.infrastructure.avue.persistence.converter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import org.flowengine.avue.domain.model.entity.AvueConfig;
import org.flowengine.infrastructure.avue.persistence.AvueConfigPO;

/** AvueConfig 领域实体 ↔ 持久化对象转换器（M4 avue 批：字段集差分=0，含 updateTime/version/null 语义）。 */
public final class AvueConfigConverter {

    private AvueConfigConverter() {
    }

    public static AvueConfig toDomain(AvueConfigPO po) {
        if (po == null) {
            return null;
        }
        AvueConfig entity = new AvueConfig();
        entity.setId(po.getId());
        entity.setConfigName(po.getConfigName());
        entity.setConfigDesc(po.getConfigDesc());
        entity.setOptionJson(po.getOptionJson());
        entity.setStatus(po.getStatus());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        entity.setVersion(po.getVersion());
        return entity;
    }

    public static AvueConfigPO toPO(AvueConfig entity) {
        if (entity == null) {
            return null;
        }
        AvueConfigPO po = new AvueConfigPO();
        po.setId(entity.getId());
        po.setConfigName(entity.getConfigName());
        po.setConfigDesc(entity.getConfigDesc());
        po.setOptionJson(entity.getOptionJson());
        po.setStatus(entity.getStatus());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        po.setDelFlag(entity.getDelFlag());
        po.setVersion(entity.getVersion());
        return po;
    }

    /** 列表转换保持可变 ArrayList（口径与 Mapper 直返一致） */
    public static List<AvueConfig> toDomainList(List<AvueConfigPO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(AvueConfigConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
