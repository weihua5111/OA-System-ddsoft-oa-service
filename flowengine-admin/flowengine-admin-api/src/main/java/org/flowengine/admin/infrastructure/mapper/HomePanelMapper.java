package org.flowengine.admin.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.admin.domain.entity.HomePanelEntity;

/**
 * 首页面板Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface HomePanelMapper extends BaseMapper<HomePanelEntity> {
}
