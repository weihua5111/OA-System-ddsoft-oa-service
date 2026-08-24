package org.flowengine.admin.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.domain.entity.SysContextMenu;

import java.util.List;

/**
 * 右键菜单 Mapper接口
 * 
 * 注意：XML 中已定义所有查询方法，请使用 XML 版本以获得完整的 resultMap 支持
 */
@Mapper
public interface SysContextMenuMapper extends BaseMapper<SysContextMenu> {

    /**
     * 根据菜单ID查询绑定的右键菜单（使用 XML 定义）
     */
    SysContextMenu selectByMenuId(@Param("menuId") Long menuId);

    /**
     * 根据菜单ID查询启用的右键菜单（使用 XML 定义）
     */
    SysContextMenu selectEnabledByMenuId(@Param("menuId") Long menuId);

    /**
     * 批量查询启用的右键菜单（使用 XML 定义）
     */
    List<SysContextMenu> selectEnabledByMenuIds(@Param("menuIds") List<Long> menuIds);
}
