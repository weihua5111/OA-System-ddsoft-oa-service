package org.flowengine.infrastructure.pm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.flowengine.pm.domain.model.entity.PmTask;
import org.apache.ibatis.annotations.Mapper;

/** pm_task Mapper（ */
@Mapper
public interface PmTaskMapper extends BaseMapper<PmTask> {
}
