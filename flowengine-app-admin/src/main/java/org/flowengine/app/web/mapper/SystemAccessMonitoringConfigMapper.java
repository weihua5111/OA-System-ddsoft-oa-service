package org.flowengine.app.web.mapper;

import org.flowengine.app.web.domain.entity.SystemAccessMonitoringConfig;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 访问监控配置Mapper
 */
@Mapper
public interface SystemAccessMonitoringConfigMapper extends BaseMapper<SystemAccessMonitoringConfig> {
}
