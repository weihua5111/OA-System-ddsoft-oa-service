package org.flowengine.infrastructure.pm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.flowengine.infrastructure.pm.persistence.PmStagePO;
import org.apache.ibatis.annotations.Mapper;

/** pm_stage Mapper（ */
@Mapper
public interface PmStageMapper extends BaseMapper<PmStagePO> {
}
