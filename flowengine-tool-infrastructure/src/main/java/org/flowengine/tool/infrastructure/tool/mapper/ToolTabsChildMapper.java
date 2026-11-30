package org.flowengine.tool.infrastructure.tool.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.tool.domain.model.tool.entity.ToolTabsChild;

/**
 * 选项卡子项 Mapper
 */
@Mapper
public interface ToolTabsChildMapper extends BaseMapper<ToolTabsChild> {
}
