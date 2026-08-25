package org.flowengine.portal.infrastructure.portal.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.portal.domain.model.entity.PortalPanelUsage;

/**
 * 面板使用记录Mapper
 */
@Mapper
public interface PortalPanelUsageMapper extends BaseMapper<PortalPanelUsage> {
}
