package org.flowengine.infrastructure.studio.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.studio.domain.model.entity.StudioPage;

/**
 * Studio 页面 Mapper
 *
 * @author chenweihua
 */
@Mapper
public interface StudioPageMapper extends BaseMapper<StudioPage> {
}
