package org.flowengine.reservation.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.reservation.infrastructure.persistence.FeRsvStatSnapshotPO;
import org.flowengine.reservation.domain.entity.FeRsvStatSnapshot;

/**
 * 统计快照 Mapper。upsert 走 PG ON CONFLICT（uk 五元组），metric_value jsonb 显式 cast。
 */
@Mapper
public interface FeRsvStatSnapshotMapper extends BaseMapper<FeRsvStatSnapshotPO> {

    void upsert(@Param("s") FeRsvStatSnapshot snapshotAware);
}
