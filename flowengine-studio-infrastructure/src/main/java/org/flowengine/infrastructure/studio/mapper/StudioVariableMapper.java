package org.flowengine.infrastructure.studio.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.studio.domain.model.entity.StudioVariable;

/**
 * Studio 变量 Mapper
 *
 * 20260923-chenweihua
 *
 * @author chenweihua
 */
@Mapper
public interface StudioVariableMapper extends BaseMapper<StudioVariable> {
}
