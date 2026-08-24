package org.flowengine.admin.infrastructure.business.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.admin.domain.model.business.entity.MobileTabbar;

import java.util.List;

/**
 * 移动端TabBar配置Mapper接口
 */
@Mapper
public interface MobileTabbarMapper extends BaseMapper<MobileTabbar> {

    /**
     * 查询已启用的配置
     */
    @Select("""
        SELECT id, config_name, effective_user, effective_dept, effective_role,
               is_enabled, custom_button, button_height,
               show_address_bar, address_bar_editable, url_open_method,
               tab_position, show_title_bar, show_tab_bar, merge_title_tab_bar, merge_bar_order,
               vertical_tab_menu, new_tab_default_name,
               title_bar_height, tab_bar_height, tab_bar_bg_color,
               tab_bar_buttons, custom_buttons,
               content, sort, tenant_id, create_by, create_time, update_by, update_time, del_flag
        FROM sys_mobile_tabbar
        WHERE del_flag = 0 AND is_enabled = '1'
        ORDER BY sort, create_time DESC
        """)
    List<MobileTabbar> selectEnabled();

    /**
     * 根据ID查询
     */
    @Select("""
        SELECT id, config_name, effective_user, effective_dept, effective_role,
               is_enabled, custom_button, button_height,
               show_address_bar, address_bar_editable, url_open_method,
               tab_position, show_title_bar, show_tab_bar, merge_title_tab_bar, merge_bar_order,
               vertical_tab_menu, new_tab_default_name,
               title_bar_height, tab_bar_height, tab_bar_bg_color,
               tab_bar_buttons, custom_buttons,
               content, sort, tenant_id, create_by, create_time, update_by, update_time, del_flag
        FROM sys_mobile_tabbar
        WHERE id = #{id} AND del_flag = 0
        """)
    MobileTabbar selectById(@Param("id") Long id);

    /**
     * 逻辑删除
     */
    @Update("UPDATE sys_mobile_tabbar SET del_flag = 1 WHERE id = #{id}")
    int deleteById(@Param("id") Long id);

    /**
     * 根据用户ID查询生效配置
     */
    @Select("""
        SELECT id, config_name, effective_user, effective_dept, effective_role,
               is_enabled, custom_button, button_height,
               show_address_bar, address_bar_editable, url_open_method,
               tab_position, show_title_bar, show_tab_bar, merge_title_tab_bar, merge_bar_order,
               vertical_tab_menu, new_tab_default_name,
               title_bar_height, tab_bar_height, tab_bar_bg_color,
               tab_bar_buttons, custom_buttons,
               content, sort, tenant_id, create_by, create_time, update_by, update_time, del_flag
        FROM sys_mobile_tabbar
        WHERE del_flag = 0 AND is_enabled = '1'
          AND (effective_user IS NULL OR effective_user = '' OR effective_user LIKE CONCAT('%', #{userId}, '%'))
        ORDER BY sort, create_time DESC
        LIMIT 1
        """)
    MobileTabbar selectByUserId(@Param("userId") String userId);
}
