package org.flowengine.infrastructure.studio.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.studio.domain.model.entity.StudioComponent;

/**
 * Studio 组件定义 Mapper
 *
 * @author chenweihua
 */
@Mapper
public interface StudioComponentMapper extends BaseMapper<StudioComponent> {
}
