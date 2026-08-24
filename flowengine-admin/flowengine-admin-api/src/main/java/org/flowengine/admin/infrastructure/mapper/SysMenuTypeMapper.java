package org.flowengine.admin.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.admin.domain.entity.SysMenuType;

/**
 * 菜单类型Mapper
 */
@Mapper
public interface SysMenuTypeMapper extends BaseMapper<SysMenuType> {
}
