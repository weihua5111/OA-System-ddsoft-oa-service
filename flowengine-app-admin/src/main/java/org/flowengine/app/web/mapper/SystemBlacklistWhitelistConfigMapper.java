package org.flowengine.app.web.mapper;

import org.flowengine.app.web.domain.entity.SystemBlacklistWhitelistConfig;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 黑白名单配置Mapper
 */
@Mapper
public interface SystemBlacklistWhitelistConfigMapper extends BaseMapper<SystemBlacklistWhitelistConfig> {
}
