package org.flowengine.admin.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.domain.entity.SysMenuTypeConfig;

/**
 * 菜单类型扩展配置 Mapper接口
 * 
 * 注意：XML 中已定义所有查询方法，请使用 XML 版本以获得完整的 resultMap 支持
 */
@Mapper
public interface SysMenuTypeConfigMapper extends BaseMapper<SysMenuTypeConfig> {

    /**
     * 根据菜单类型ID查询配置（使用 XML 定义）
     *
     * @param menuTypeId 菜单类型ID
     * @return 菜单类型配置
     */
    SysMenuTypeConfig selectByMenuTypeId(@Param("menuTypeId") Long menuTypeId);

    /**
     * 根据菜单类型ID删除配置（使用 XML 定义）
     *
     * @param menuTypeId 菜单类型ID
     * @return 删除数量
     */
    int deleteByMenuTypeId(@Param("menuTypeId") Long menuTypeId);
}
