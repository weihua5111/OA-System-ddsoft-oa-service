package org.flowengine.portal.infrastructure.portal.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.portal.domain.model.entity.PortalHomeNavigation;

@Mapper
public interface PortalHomeNavigationMapper extends BaseMapper<PortalHomeNavigation> {
}
