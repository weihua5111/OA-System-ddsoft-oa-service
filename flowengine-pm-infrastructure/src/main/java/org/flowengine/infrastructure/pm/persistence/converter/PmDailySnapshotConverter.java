package org.flowengine.infrastructure.pm.persistence.converter;

import org.flowengine.infrastructure.pm.persistence.PmDailySnapshotPO;
import org.flowengine.pm.domain.model.entity.PmDailySnapshot;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** PmDailySnapshot 领域实体 ↔ 持久化对象转换器（M4 pm P2：字段集差分=0，含 updateTime/null 语义；无 delFlag）。 */
public final class PmDailySnapshotConverter {

    private PmDailySnapshotConverter() {
    }

    public static PmDailySnapshot toDomain(PmDailySnapshotPO po) {
        if (po == null) {
            return null;
        }
        PmDailySnapshot entity = new PmDailySnapshot();
        entity.setId(po.getId());
        entity.setProjectId(po.getProjectId());
        entity.setSnapshotDate(po.getSnapshotDate());
        entity.setIterationId(po.getIterationId());
        entity.setRemainingHours(po.getRemainingHours());
        entity.setTotalHours(po.getTotalHours());
        entity.setRemainingPoints(po.getRemainingPoints());
        entity.setTotalPoints(po.getTotalPoints());
        entity.setStatusCountsJson(po.getStatusCountsJson());
        entity.setPv(po.getPv());
        entity.setEv(po.getEv());
        entity.setAc(po.getAc());
        entity.setProgress(po.getProgress());
        entity.setHealth(po.getHealth());
        entity.setTenantId(po.getTenantId());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static PmDailySnapshotPO toPO(PmDailySnapshot entity) {
        if (entity == null) {
            return null;
        }
        PmDailySnapshotPO po = new PmDailySnapshotPO();
        po.setId(entity.getId());
        po.setProjectId(entity.getProjectId());
        po.setSnapshotDate(entity.getSnapshotDate());
        po.setIterationId(entity.getIterationId());
        po.setRemainingHours(entity.getRemainingHours());
        po.setTotalHours(entity.getTotalHours());
        po.setRemainingPoints(entity.getRemainingPoints());
        po.setTotalPoints(entity.getTotalPoints());
        po.setStatusCountsJson(entity.getStatusCountsJson());
        po.setPv(entity.getPv());
        po.setEv(entity.getEv());
        po.setAc(entity.getAc());
        po.setProgress(entity.getProgress());
        po.setHealth(entity.getHealth());
        po.setTenantId(entity.getTenantId());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }

    /** 列表转换保持可变 ArrayList（口径与 Mapper 直返一致），null 返回空列表 */
    public static List<PmDailySnapshot> toDomainList(List<PmDailySnapshotPO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(PmDailySnapshotConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
