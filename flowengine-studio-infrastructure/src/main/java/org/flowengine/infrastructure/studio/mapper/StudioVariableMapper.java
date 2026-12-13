package org.flowengine.infrastructure.studio.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.infrastructure.studio.persistence.StudioVariablePO;

/**
 * Studio 变量 Mapper
 *
 *
 */
@Mapper
public interface StudioVariableMapper extends BaseMapper<StudioVariablePO> {
}
