package org.flowengine.admin.infrastructure.business.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.*;
import org.flowengine.admin.domain.model.business.entity.AppPageConfig;
import java.util.List;

@Mapper
public interface AppPageConfigMapper extends BaseMapper<AppPageConfig> {
    @Select("SELECT id, config_name, effect_page, config_type, is_enabled, page_title, title_color, title_align, copywriting_title, copywriting_content, copywriting_color, show_user_avatar, show_user_name, show_user_dept, avatar_url, module_news_enabled, module_schedule_enabled, module_approval_enabled, module_message_enabled, module_contact_enabled, module_service_enabled, layout_type, columns_count, item_spacing, background_color, background_image, border_radius, effective_user, effective_dept, effective_role, content, sort, tenant_id, create_by, create_time, update_by, update_time, del_flag FROM sys_app_page_config WHERE del_flag = 0 AND effect_page = #{effectPage} ORDER BY sort, create_time DESC")
    List<AppPageConfig> selectByEffectPage(@Param("effectPage") String effectPage);
    @Select("SELECT id, config_name, effect_page, config_type, is_enabled, page_title, title_color, title_align, copywriting_title, copywriting_content, copywriting_color, show_user_avatar, show_user_name, show_user_dept, avatar_url, module_news_enabled, module_schedule_enabled, module_approval_enabled, module_message_enabled, module_contact_enabled, module_service_enabled, layout_type, columns_count, item_spacing, background_color, background_image, border_radius, effective_user, effective_dept, effective_role, content, sort, tenant_id, create_by, create_time, update_by, update_time, del_flag FROM sys_app_page_config WHERE del_flag = 0 AND config_type = #{configType} ORDER BY sort")
    List<AppPageConfig> selectByConfigType(@Param("configType") String configType);
    @Select("SELECT id, config_name, effect_page, config_type, is_enabled, page_title, title_color, title_align, copywriting_title, copywriting_content, copywriting_color, show_user_avatar, show_user_name, show_user_dept, avatar_url, module_news_enabled, module_schedule_enabled, module_approval_enabled, module_message_enabled, module_contact_enabled, module_service_enabled, layout_type, columns_count, item_spacing, background_color, background_image, border_radius, effective_user, effective_dept, effective_role, content, sort, tenant_id, create_by, create_time, update_by, update_time, del_flag FROM sys_app_page_config WHERE del_flag = 0 AND is_enabled = '1' ORDER BY sort")
    List<AppPageConfig> selectEnabled();
    @Select("SELECT id, config_name, effect_page, config_type, is_enabled, page_title, title_color, title_align, copywriting_title, copywriting_content, copywriting_color, show_user_avatar, show_user_name, show_user_dept, avatar_url, module_news_enabled, module_schedule_enabled, module_approval_enabled, module_message_enabled, module_contact_enabled, module_service_enabled, layout_type, columns_count, item_spacing, background_color, background_image, border_radius, effective_user, effective_dept, effective_role, content, sort, tenant_id, create_by, create_time, update_by, update_time, del_flag FROM sys_app_page_config WHERE id = #{id} AND del_flag = 0")
    AppPageConfig selectById(@Param("id") Long id);
    @Update("UPDATE sys_app_page_config SET del_flag = 1 WHERE id = #{id}")
    int deleteById(@Param("id") Long id);
}
