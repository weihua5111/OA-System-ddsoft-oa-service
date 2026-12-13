package org.flowengine.infrastructure.studio.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.infrastructure.studio.persistence.StudioCanvasPO;

/**
 * Studio 画布 Mapper
 *
 */
@Mapper
public interface StudioCanvasMapper extends BaseMapper<StudioCanvasPO> {
}
