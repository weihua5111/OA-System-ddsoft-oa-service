package org.flowengine.infrastructure.studio.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.studio.domain.model.entity.StudioComponentSet;

/**
 * Studio 组件集 Mapper
 *
 * @author chenweihua
 */
@Mapper
public interface StudioComponentSetMapper extends BaseMapper<StudioComponentSet> {
}
