package org.flowengine.infrastructure.studio.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.studio.domain.model.entity.StudioEvent;

/**
 * Studio 事件 Mapper
 *
 * 20260923-chenweihua
 *
 * @author chenweihua
 */
@Mapper
public interface StudioEventMapper extends BaseMapper<StudioEvent> {
}
