package org.flowengine.infrastructure.pm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.flowengine.infrastructure.pm.persistence.PmTaskUserPO;
import org.apache.ibatis.annotations.Mapper;

/** pm_task_user Mapper（ */
@Mapper
public interface PmTaskUserMapper extends BaseMapper<PmTaskUserPO> {
}
