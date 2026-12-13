package org.flowengine.infrastructure.pm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.flowengine.infrastructure.pm.persistence.PmIterationPO;
import org.apache.ibatis.annotations.Mapper;

/** pm_iteration Mapper（ */
@Mapper
public interface PmIterationMapper extends BaseMapper<PmIterationPO> {
}
