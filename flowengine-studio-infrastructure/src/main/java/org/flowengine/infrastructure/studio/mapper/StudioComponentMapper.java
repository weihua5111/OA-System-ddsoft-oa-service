package org.flowengine.infrastructure.studio.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.infrastructure.studio.persistence.StudioComponentPO;

/**
 * Studio 组件定义 Mapper
 *
 */
@Mapper
public interface StudioComponentMapper extends BaseMapper<StudioComponentPO> {
}
