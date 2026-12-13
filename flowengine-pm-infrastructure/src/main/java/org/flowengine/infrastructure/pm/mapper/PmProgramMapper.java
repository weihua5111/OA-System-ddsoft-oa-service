package org.flowengine.infrastructure.pm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.flowengine.infrastructure.pm.persistence.PmProgramPO;
import org.apache.ibatis.annotations.Mapper;

/** pm_program Mapper（ */
@Mapper
public interface PmProgramMapper extends BaseMapper<PmProgramPO> {
}
