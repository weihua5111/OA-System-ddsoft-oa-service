package org.flowengine.infrastructure.studio.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.studio.domain.model.entity.StudioCanvas;

/**
 * Studio 画布 Mapper
 *
 * @author chenweihua
 */
@Mapper
public interface StudioCanvasMapper extends BaseMapper<StudioCanvas> {
}
