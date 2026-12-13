package org.flowengine.infrastructure.pm.persistence.converter;

import org.flowengine.infrastructure.pm.persistence.PmProgramPO;
import org.flowengine.pm.domain.model.entity.PmProgram;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** PmProgram 领域实体 ↔ 持久化对象转换器（M4 pm P1：字段集差分=0，含 updateTime/null 语义）。 */
public final class PmProgramConverter {

    private PmProgramConverter() {
    }

    public static PmProgram toDomain(PmProgramPO po) {
        if (po == null) {
            return null;
        }
        PmProgram entity = new PmProgram();
        entity.setId(po.getId());
        entity.setProgramCode(po.getProgramCode());
        entity.setName(po.getName());
        entity.setParentId(po.getParentId());
        entity.setOwnerId(po.getOwnerId());
        entity.setOwnerName(po.getOwnerName());
        entity.setDescription(po.getDescription());
        entity.setStatus(po.getStatus());
        entity.setSortNo(po.getSortNo());
        entity.setVersion(po.getVersion());
        entity.setTenantId(po.getTenantId());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        return entity;
    }

    public static PmProgramPO toPO(PmProgram entity) {
        if (entity == null) {
            return null;
        }
        PmProgramPO po = new PmProgramPO();
        po.setId(entity.getId());
        po.setProgramCode(entity.getProgramCode());
        po.setName(entity.getName());
        po.setParentId(entity.getParentId());
        po.setOwnerId(entity.getOwnerId());
        po.setOwnerName(entity.getOwnerName());
        po.setDescription(entity.getDescription());
        po.setStatus(entity.getStatus());
        po.setSortNo(entity.getSortNo());
        po.setVersion(entity.getVersion());
        po.setTenantId(entity.getTenantId());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        po.setDelFlag(entity.getDelFlag());
        return po;
    }

    /** 列表转换保持可变 ArrayList（调用方存在原地排序，口径与 Mapper 直返一致） */
    public static List<PmProgram> toDomainList(List<PmProgramPO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(PmProgramConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
