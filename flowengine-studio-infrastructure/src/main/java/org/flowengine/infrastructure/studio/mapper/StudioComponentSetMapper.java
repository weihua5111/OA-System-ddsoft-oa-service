package org.flowengine.infrastructure.studio.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.infrastructure.studio.persistence.StudioComponentSetPO;

/**
 * Studio 组件集 Mapper
 *
 */
@Mapper
public interface StudioComponentSetMapper extends BaseMapper<StudioComponentSetPO> {
}
