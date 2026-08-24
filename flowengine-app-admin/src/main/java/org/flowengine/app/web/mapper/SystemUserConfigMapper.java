package org.flowengine.app.web.mapper;

import org.flowengine.app.web.domain.entity.SystemUserConfig;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 用户配置 Mapper
 *
 * @author flowengine
 */
@Mapper
public interface SystemUserConfigMapper extends BaseMapper<SystemUserConfig> {
}