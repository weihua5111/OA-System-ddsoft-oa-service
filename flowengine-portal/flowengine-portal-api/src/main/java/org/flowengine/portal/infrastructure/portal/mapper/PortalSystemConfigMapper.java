package org.flowengine.portal.infrastructure.portal.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.portal.domain.model.entity.PortalSystemConfig;

@Mapper
public interface PortalSystemConfigMapper extends BaseMapper<PortalSystemConfig> {
}
