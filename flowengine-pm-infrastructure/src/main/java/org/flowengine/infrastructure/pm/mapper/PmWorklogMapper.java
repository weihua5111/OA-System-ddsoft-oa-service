package org.flowengine.infrastructure.pm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.flowengine.infrastructure.pm.persistence.PmWorklogPO;
import org.apache.ibatis.annotations.Mapper;

/** pm_worklog Mapper（ */
@Mapper
public interface PmWorklogMapper extends BaseMapper<PmWorklogPO> {
}
