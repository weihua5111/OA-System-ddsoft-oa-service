package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.DcimFloorplan;

import java.util.Optional;

/** DCIM 机房图纸仓储：按租户 + 图纸名唯一定位，保存时由实现负责 revision 乐观锁。 */
public interface DcimFloorplanRepository {
    Optional<DcimFloorplan> findByName(String tenantId, String drawingName);

    DcimFloorplan save(DcimFloorplan entity);
}
