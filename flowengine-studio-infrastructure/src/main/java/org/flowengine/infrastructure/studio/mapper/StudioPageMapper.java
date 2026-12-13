package org.flowengine.infrastructure.studio.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.infrastructure.studio.persistence.StudioPagePO;

/**
 * Studio 页面 Mapper
 *
 */
@Mapper
public interface StudioPageMapper extends BaseMapper<StudioPagePO> {
}
