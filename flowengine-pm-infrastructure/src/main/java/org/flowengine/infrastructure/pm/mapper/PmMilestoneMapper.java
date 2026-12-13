package org.flowengine.infrastructure.pm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.flowengine.infrastructure.pm.persistence.PmMilestonePO;
import org.apache.ibatis.annotations.Mapper;

/** pm_milestone Mapper（ */
@Mapper
public interface PmMilestoneMapper extends BaseMapper<PmMilestonePO> {
}
