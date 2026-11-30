package org.flowengine.infrastructure.pm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.flowengine.pm.domain.model.entity.PmProject;
import org.apache.ibatis.annotations.Mapper;

/** pm_project Mapper（ */
@Mapper
public interface PmProjectMapper extends BaseMapper<PmProject> {
}
