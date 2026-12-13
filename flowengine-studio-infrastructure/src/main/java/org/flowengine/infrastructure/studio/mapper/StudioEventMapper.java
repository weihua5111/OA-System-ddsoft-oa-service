package org.flowengine.infrastructure.studio.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.infrastructure.studio.persistence.StudioEventPO;

/**
 * Studio 事件 Mapper
 *
 *
 */
@Mapper
public interface StudioEventMapper extends BaseMapper<StudioEventPO> {
}
