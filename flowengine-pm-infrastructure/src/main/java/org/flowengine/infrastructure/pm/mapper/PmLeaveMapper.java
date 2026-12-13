package org.flowengine.infrastructure.pm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.flowengine.infrastructure.pm.persistence.PmLeavePO;
import org.apache.ibatis.annotations.Mapper;

/** pm_leave Mapper（ */
@Mapper
public interface PmLeaveMapper extends BaseMapper<PmLeavePO> {
}
