package org.flowengine.infrastructure.pm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.flowengine.infrastructure.pm.persistence.PmActivityPO;
import org.apache.ibatis.annotations.Mapper;

/** pm_activity Mapper（ */
@Mapper
public interface PmActivityMapper extends BaseMapper<PmActivityPO> {
}
