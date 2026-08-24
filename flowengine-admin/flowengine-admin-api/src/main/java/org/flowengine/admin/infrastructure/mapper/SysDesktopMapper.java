package org.flowengine.admin.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.admin.domain.entity.SysDesktopConfig;
import org.flowengine.admin.domain.entity.SysDesktopMenu;
import org.flowengine.admin.domain.entity.SysDesktopToolbar;

import java.util.List;

/**
 * 桌面配置Mapper接口
 */
@Mapper
public interface SysDesktopMapper extends BaseMapper<Object> {

    // ==================== 桌面配置 ====================

    /**
     * 查询所有桌面配置
     */
    @Select("SELECT * FROM sys_desktop_config WHERE del_flag = '0' ORDER BY order_num")
    List<SysDesktopConfig> selectAllConfigs();

    /**
     * 查询所有正常状态的桌面配置
     */
    @Select("SELECT * FROM sys_desktop_config WHERE del_flag = '0' AND status = '0' ORDER BY order_num")
    List<SysDesktopConfig> selectNormalConfigs();

    /**
     * 根据ID查询桌面配置
     */
    @Select("SELECT * FROM sys_desktop_config WHERE config_id = #{configId} AND del_flag = '0'")
    SysDesktopConfig selectConfigById(@Param("configId") Long configId);

    /**
     * 新增桌面配置
     */
    @Update("<script>" +
            "INSERT INTO sys_desktop_config (config_id, config_name, config_type, config_content, status, order_num, create_by, create_time, update_by, update_time, del_flag, tenant_code) " +
            "VALUES (#{configId}, #{configName}, #{configType}, #{configContent}, #{status}, #{orderNum}, #{createBy}, #{createTime}, #{updateBy}, #{updateTime}, #{delFlag}, #{tenantCode})" +
            "</script>")
    int insertConfig(SysDesktopConfig config);

    /**
     * 更新桌面配置
     */
    @Update("<script>" +
            "UPDATE sys_desktop_config SET config_name=#{configName}, config_type=#{configType}, config_content=#{configContent}, " +
            "status=#{status}, order_num=#{orderNum}, update_by=#{updateBy}, update_time=#{updateTime} " +
            "WHERE config_id=#{configId} AND del_flag='0'" +
            "</script>")
    int updateConfig(SysDesktopConfig config);

    /**
     * 逻辑删除桌面配置
     */
    @Update("UPDATE sys_desktop_config SET del_flag = '1' WHERE config_id = #{configId}")
    int deleteConfigById(@Param("configId") Long configId);

    // ==================== 桌面菜单 ====================

    /**
     * 根据配置ID查询桌面菜单
     */
    @Select("SELECT * FROM sys_desktop_menu WHERE config_id = #{configId} AND del_flag = '0' ORDER BY order_num")
    List<SysDesktopMenu> selectMenusByConfigId(@Param("configId") Long configId);

    /**
     * 根据菜单ID查询
     */
    @Select("SELECT * FROM sys_desktop_menu WHERE menu_id = #{menuId} AND del_flag = '0'")
    SysDesktopMenu selectMenuById(@Param("menuId") Long menuId);

    /**
     * 新增桌面菜单
     */
    @Update("<script>" +
            "INSERT INTO sys_desktop_menu (menu_id, config_id, menu_name, menu_icon, menu_url, order_num, create_by, create_time, update_by, update_time, del_flag, tenant_code) " +
            "VALUES (#{menuId}, #{configId}, #{menuName}, #{menuIcon}, #{menuUrl}, #{orderNum}, #{createBy}, #{createTime}, #{updateBy}, #{updateTime}, #{delFlag}, #{tenantCode})" +
            "</script>")
    int insertMenu(SysDesktopMenu menu);

    /**
     * 更新桌面菜单
     */
    @Update("<script>" +
            "UPDATE sys_desktop_menu SET menu_name=#{menuName}, menu_icon=#{menuIcon}, menu_url=#{menuUrl}, " +
            "order_num=#{orderNum}, update_by=#{updateBy}, update_time=#{updateTime} " +
            "WHERE menu_id=#{menuId} AND del_flag='0'" +
            "</script>")
    int updateMenu(SysDesktopMenu menu);

    /**
     * 逻辑删除桌面菜单
     */
    @Update("UPDATE sys_desktop_menu SET del_flag = '1' WHERE menu_id = #{menuId}")
    int deleteMenuById(@Param("menuId") Long menuId);

    /**
     * 根据配置ID删除所有菜单
     */
    @Update("UPDATE sys_desktop_menu SET del_flag = '1' WHERE config_id = #{configId}")
    int deleteMenusByConfigId(@Param("configId") Long configId);

    // ==================== 桌面工具栏 ====================

    /**
     * 根据配置ID查询工具栏
     */
    @Select("SELECT * FROM sys_desktop_toolbar WHERE config_id = #{configId} AND del_flag = '0' ORDER BY order_num")
    List<SysDesktopToolbar> selectToolbarsByConfigId(@Param("configId") Long configId);

    /**
     * 根据ID查询工具栏
     */
    @Select("SELECT * FROM sys_desktop_toolbar WHERE toolbar_id = #{toolbarId} AND del_flag = '0'")
    SysDesktopToolbar selectToolbarById(@Param("toolbarId") Long toolbarId);

    /**
     * 新增工具栏
     */
    @Update("<script>" +
            "INSERT INTO sys_desktop_toolbar (toolbar_id, config_id, toolbar_name, toolbar_icon, toolbar_type, toolbar_action, order_num, create_by, create_time, update_by, update_time, del_flag, tenant_code) " +
            "VALUES (#{toolbarId}, #{configId}, #{toolbarName}, #{toolbarIcon}, #{toolbarType}, #{toolbarAction}, #{orderNum}, #{createBy}, #{createTime}, #{updateBy}, #{updateTime}, #{delFlag}, #{tenantCode})" +
            "</script>")
    int insertToolbar(SysDesktopToolbar toolbar);

    /**
     * 更新工具栏
     */
    @Update("<script>" +
            "UPDATE sys_desktop_toolbar SET toolbar_name=#{toolbarName}, toolbar_icon=#{toolbarIcon}, toolbar_type=#{toolbarType}, " +
            "toolbar_action=#{toolbarAction}, order_num=#{orderNum}, update_by=#{updateBy}, update_time=#{updateTime} " +
            "WHERE toolbar_id=#{toolbarId} AND del_flag='0'" +
            "</script>")
    int updateToolbar(SysDesktopToolbar toolbar);

    /**
     * 逻辑删除工具栏
     */
    @Update("UPDATE sys_desktop_toolbar SET del_flag = '1' WHERE toolbar_id = #{toolbarId}")
    int deleteToolbarById(@Param("toolbarId") Long toolbarId);

    /**
     * 根据配置ID删除所有工具栏
     */
    @Update("UPDATE sys_desktop_toolbar SET del_flag = '1' WHERE config_id = #{configId}")
    int deleteToolbarsByConfigId(@Param("configId") Long configId);
}
