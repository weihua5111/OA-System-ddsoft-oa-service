package org.flowengine.admin.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.domain.entity.SysMenuExtend;

import java.util.List;

/**
 * 菜单扩展 Mapper接口
 * 
 * 注意：XML 中已定义所有查询方法，请使用 XML 版本以获得完整的 resultMap 支持
 */
@Mapper
public interface SysMenuExtendMapper extends BaseMapper<SysMenuExtend> {

    /**
     * 根据菜单ID查询扩展信息（使用 XML 定义）
     */
    SysMenuExtend selectByMenuId(@Param("menuId") Long menuId);

    /**
     * 批量根据菜单ID查询扩展信息（使用 XML 定义）
     */
    List<SysMenuExtend> selectByMenuIds(@Param("menuIds") List<Long> menuIds);

    /**
     * 根据验证类型查询菜单ID列表（使用 XML 定义）
     */
    List<Long> selectMenuIdsByVerifyType(@Param("verifyType") Integer verifyType);

    /**
     * 查询需要显示微标的菜单（使用 XML 定义）
     */
    List<SysMenuExtend> selectMenusWithMicroscale();
}
