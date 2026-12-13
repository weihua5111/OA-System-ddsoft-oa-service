package org.flowengine.infrastructure.pm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.flowengine.infrastructure.pm.persistence.PmCalendarPO;
import org.apache.ibatis.annotations.Mapper;

/** pm_calendar Mapper（ */
@Mapper
public interface PmCalendarMapper extends BaseMapper<PmCalendarPO> {
}
