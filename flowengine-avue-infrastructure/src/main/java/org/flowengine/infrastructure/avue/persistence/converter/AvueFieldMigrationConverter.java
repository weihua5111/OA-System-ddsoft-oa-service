package org.flowengine.infrastructure.avue.persistence.converter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import org.flowengine.avue.domain.model.entity.AvueFieldMigration;
import org.flowengine.infrastructure.avue.persistence.AvueFieldMigrationPO;

/** AvueFieldMigration 领域实体 ↔ 持久化对象转换器（M4 avue 批：字段集差分=0，含审计脚本列/null 语义）。 */
public final class AvueFieldMigrationConverter {

    private AvueFieldMigrationConverter() {
    }

    public static AvueFieldMigration toDomain(AvueFieldMigrationPO po) {
        if (po == null) {
            return null;
        }
        AvueFieldMigration entity = new AvueFieldMigration();
        entity.setId(po.getId());
        entity.setFormKey(po.getFormKey());
        entity.setTableId(po.getTableId());
        entity.setTableName(po.getTableName());
        entity.setFormVersion(po.getFormVersion());
        entity.setChangeKind(po.getChangeKind());
        entity.setOldField(po.getOldField());
        entity.setNewField(po.getNewField());
        entity.setOldColumn(po.getOldColumn());
        entity.setNewColumn(po.getNewColumn());
        entity.setOldType(po.getOldType());
        entity.setNewType(po.getNewType());
        entity.setForwardSql(po.getForwardSql());
        entity.setRollbackSql(po.getRollbackSql());
        entity.setStatus(po.getStatus());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setExecutedBy(po.getExecutedBy());
        entity.setExecutedAt(po.getExecutedAt());
        entity.setDelFlag(po.getDelFlag());
        return entity;
    }

    public static AvueFieldMigrationPO toPO(AvueFieldMigration entity) {
        if (entity == null) {
            return null;
        }
        AvueFieldMigrationPO po = new AvueFieldMigrationPO();
        po.setId(entity.getId());
        po.setFormKey(entity.getFormKey());
        po.setTableId(entity.getTableId());
        po.setTableName(entity.getTableName());
        po.setFormVersion(entity.getFormVersion());
        po.setChangeKind(entity.getChangeKind());
        po.setOldField(entity.getOldField());
        po.setNewField(entity.getNewField());
        po.setOldColumn(entity.getOldColumn());
        po.setNewColumn(entity.getNewColumn());
        po.setOldType(entity.getOldType());
        po.setNewType(entity.getNewType());
        po.setForwardSql(entity.getForwardSql());
        po.setRollbackSql(entity.getRollbackSql());
        po.setStatus(entity.getStatus());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setExecutedBy(entity.getExecutedBy());
        po.setExecutedAt(entity.getExecutedAt());
        po.setDelFlag(entity.getDelFlag());
        return po;
    }

    public static List<AvueFieldMigration> toDomainList(List<AvueFieldMigrationPO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(AvueFieldMigrationConverter::toDomain)
                .collect(Collectors.toCollection(ArrayList::new));
    }
}
