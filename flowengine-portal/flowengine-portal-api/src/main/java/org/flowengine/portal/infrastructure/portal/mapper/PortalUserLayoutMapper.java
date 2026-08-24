package org.flowengine.portal.infrastructure.portal.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.portal.domain.model.entity.PortalUserLayout;

/**
 * 用户面板布局Mapper
 */
@Mapper
public interface PortalUserLayoutMapper extends BaseMapper<PortalUserLayout> {
}
