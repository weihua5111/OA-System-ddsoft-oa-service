package org.flowengine.admin.infrastructure.business.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.*;
import org.flowengine.admin.domain.model.business.entity.FaAppConfig;
import java.util.List;

@Mapper
public interface FaAppConfigMapper extends BaseMapper<FaAppConfig> {
    @Select("SELECT id, config_name, config_type, effect_page, is_enabled, carousel_items, carousel_auto_play, carousel_interval, carousel_height, carousel_indicator, carousel_arrow, quick_items, quick_columns, quick_style, quick_show_label, tabbar_items, tabbar_position, tabbar_height, tabbar_bg_color, tabbar_active_color, tabbar_inactive_color, display_style, sort, effective_user, effective_dept, effective_role, content, tenant_id, create_by, create_time, update_by, update_time, del_flag FROM sys_faapp_config WHERE del_flag = 0 AND config_type = #{configType} ORDER BY sort, create_time DESC")
    List<FaAppConfig> selectByConfigType(@Param("configType") String configType);
    @Select("SELECT id, config_name, config_type, effect_page, is_enabled, carousel_items, carousel_auto_play, carousel_interval, carousel_height, carousel_indicator, carousel_arrow, quick_items, quick_columns, quick_style, quick_show_label, tabbar_items, tabbar_position, tabbar_height, tabbar_bg_color, tabbar_active_color, tabbar_inactive_color, display_style, sort, effective_user, effective_dept, effective_role, content, tenant_id, create_by, create_time, update_by, update_time, del_flag FROM sys_faapp_config WHERE del_flag = 0 AND effect_page = #{effectPage} ORDER BY sort")
    List<FaAppConfig> selectByEffectPage(@Param("effectPage") String effectPage);
    @Select("SELECT id, config_name, config_type, effect_page, is_enabled, carousel_items, carousel_auto_play, carousel_interval, carousel_height, carousel_indicator, carousel_arrow, quick_items, quick_columns, quick_style, quick_show_label, tabbar_items, tabbar_position, tabbar_height, tabbar_bg_color, tabbar_active_color, tabbar_inactive_color, display_style, sort, effective_user, effective_dept, effective_role, content, tenant_id, create_by, create_time, update_by, update_time, del_flag FROM sys_faapp_config WHERE del_flag = 0 AND is_enabled = '1' ORDER BY sort")
    List<FaAppConfig> selectEnabled();
    @Select("SELECT id, config_name, config_type, effect_page, is_enabled, carousel_items, carousel_auto_play, carousel_interval, carousel_height, carousel_indicator, carousel_arrow, quick_items, quick_columns, quick_style, quick_show_label, tabbar_items, tabbar_position, tabbar_height, tabbar_bg_color, tabbar_active_color, tabbar_inactive_color, display_style, sort, effective_user, effective_dept, effective_role, content, tenant_id, create_by, create_time, update_by, update_time, del_flag FROM sys_faapp_config WHERE id = #{id} AND del_flag = 0")
    FaAppConfig selectById(@Param("id") Long id);
    @Update("UPDATE sys_faapp_config SET del_flag = 1 WHERE id = #{id}")
    int deleteById(@Param("id") Long id);
}
