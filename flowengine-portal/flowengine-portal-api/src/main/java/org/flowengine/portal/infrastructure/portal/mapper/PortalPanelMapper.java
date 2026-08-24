package org.flowengine.portal.infrastructure.portal.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.portal.domain.model.entity.PortalPanel;

/**
 * 门户面板Mapper
 */
@Mapper
public interface PortalPanelMapper extends BaseMapper<PortalPanel> {
}
