package org.flowengine.app.web.mapper;

import org.flowengine.app.web.domain.entity.SystemWatermarkConfig;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 水印配置Mapper
 */
@Mapper
public interface SystemWatermarkConfigMapper extends BaseMapper<SystemWatermarkConfig> {
}
