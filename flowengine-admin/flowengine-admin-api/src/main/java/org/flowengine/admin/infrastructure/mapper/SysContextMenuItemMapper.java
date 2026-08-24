package org.flowengine.admin.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.domain.entity.SysContextMenuItem;

import java.util.List;

/**
 * 右键菜单项Mapper接口
 */
@Mapper
public interface SysContextMenuItemMapper extends BaseMapper<SysContextMenuItem> {

    /**
     * 根据右键菜单ID查询菜单项
     * @param contextMenuId 右键菜单ID
     * @return 菜单项列表
     */
    List<SysContextMenuItem> selectByContextMenuId(@Param("contextMenuId") Long contextMenuId);

    /**
     * 根据右键菜单ID查询启用的菜单项
     *
     * @param contextMenuId 右键菜单ID
     * @return 菜单项列表
     */
    List<SysContextMenuItem> selectEnabledByContextMenuId(@Param("contextMenuId") Long contextMenuId);

    /**
     * 根据右键菜单ID删除菜单项
     * @param contextMenuId 右键菜单ID
     * @return 删除数量
     */
    int deleteByContextMenuId(@Param("contextMenuId") Long contextMenuId);

    /**
     * 批量查询菜单项
     * @param contextMenuIds 右键菜单ID列表
     * @return 菜单项列表
     */
    List<SysContextMenuItem> selectByContextMenuIds(@Param("contextMenuIds") List<Long> contextMenuIds);
}
