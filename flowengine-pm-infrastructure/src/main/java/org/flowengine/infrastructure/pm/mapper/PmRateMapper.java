package org.flowengine.infrastructure.pm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.flowengine.infrastructure.pm.persistence.PmRatePO;
import org.apache.ibatis.annotations.Mapper;

/** pm_rate Mapper（ */
@Mapper
public interface PmRateMapper extends BaseMapper<PmRatePO> {
}
