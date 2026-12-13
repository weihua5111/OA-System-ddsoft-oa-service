package org.flowengine.infrastructure.pm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.flowengine.infrastructure.pm.persistence.PmDailySnapshotPO;
import org.apache.ibatis.annotations.Mapper;

/** pm_daily_snapshot Mapper（ */
@Mapper
public interface PmDailySnapshotMapper extends BaseMapper<PmDailySnapshotPO> {
}
