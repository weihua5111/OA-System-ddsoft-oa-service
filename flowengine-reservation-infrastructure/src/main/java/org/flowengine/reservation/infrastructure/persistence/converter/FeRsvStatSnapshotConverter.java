package org.flowengine.reservation.infrastructure.persistence.converter;

import org.flowengine.reservation.domain.entity.FeRsvStatSnapshot;
import org.flowengine.reservation.infrastructure.persistence.FeRsvStatSnapshotPO;

/**
 * 20261009-chenweihua
 * FeRsvStatSnapshot 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeRsvStatSnapshotConverter {

    private FeRsvStatSnapshotConverter() {
    }

    public static FeRsvStatSnapshot toDomain(FeRsvStatSnapshotPO po) {
        if (po == null) {
            return null;
        }
        FeRsvStatSnapshot entity = new FeRsvStatSnapshot();
        entity.setId(po.getId());
        entity.setSnapshotDate(po.getSnapshotDate());
        entity.setPeriod(po.getPeriod());
        entity.setDeptId(po.getDeptId());
        entity.setSceneId(po.getSceneId());
        entity.setServiceId(po.getServiceId());
        entity.setBizForm(po.getBizForm());
        entity.setMetricKey(po.getMetricKey());
        entity.setMetricValue(po.getMetricValue());
        entity.setRefreshTime(po.getRefreshTime());
        return entity;
    }

    public static FeRsvStatSnapshotPO toPO(FeRsvStatSnapshot entity) {
        if (entity == null) {
            return null;
        }
        FeRsvStatSnapshotPO po = new FeRsvStatSnapshotPO();
        po.setId(entity.getId());
        po.setSnapshotDate(entity.getSnapshotDate());
        po.setPeriod(entity.getPeriod());
        po.setDeptId(entity.getDeptId());
        po.setSceneId(entity.getSceneId());
        po.setServiceId(entity.getServiceId());
        po.setBizForm(entity.getBizForm());
        po.setMetricKey(entity.getMetricKey());
        po.setMetricValue(entity.getMetricValue());
        po.setRefreshTime(entity.getRefreshTime());
        return po;
    }
}
