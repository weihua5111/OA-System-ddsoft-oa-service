package org.flowengine.infrastructure.pm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.flowengine.infrastructure.pm.persistence.PmBaselinePO;
import org.apache.ibatis.annotations.Mapper;

/** pm_baseline Mapper（ */
@Mapper
public interface PmBaselineMapper extends BaseMapper<PmBaselinePO> {
}
