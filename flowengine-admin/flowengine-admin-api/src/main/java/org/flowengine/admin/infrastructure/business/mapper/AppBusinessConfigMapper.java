package org.flowengine.admin.infrastructure.business.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.*;
import org.flowengine.admin.domain.model.business.entity.AppBusinessConfig;
import java.util.List;

@Mapper
public interface AppBusinessConfigMapper extends BaseMapper<AppBusinessConfig> {
    @Select("SELECT id, config_type, config_name, parent_id, app_name, app_icon, web_icon, app_group, link_type, link_url, open_mode, is_show, is_default, sort, group_name, group_icon, grid_style, list_style, pc_show, app_show, title, brief_intro, display_diagram, background_image, img, img1, img2, app_list, user_list, dept_list, role_list, effective_user, effective_dept, effective_role, content, tenant_id, create_by, create_time, update_by, update_time, del_flag FROM sys_app_business_config WHERE del_flag = 0 AND config_type = #{configType} ORDER BY sort, create_time DESC")
    List<AppBusinessConfig> selectByConfigType(@Param("configType") String configType);
    @Select("SELECT id, config_type, config_name, parent_id, app_name, app_icon, web_icon, app_group, link_type, link_url, open_mode, is_show, is_default, sort, group_name, group_icon, grid_style, list_style, pc_show, app_show, title, brief_intro, display_diagram, background_image, img, img1, img2, app_list, user_list, dept_list, role_list, effective_user, effective_dept, effective_role, content, tenant_id, create_by, create_time, update_by, update_time, del_flag FROM sys_app_business_config WHERE del_flag = 0 AND parent_id = #{parentId} ORDER BY sort")
    List<AppBusinessConfig> selectByParentId(@Param("parentId") Long parentId);
    @Select("SELECT id, config_type, config_name, parent_id, app_name, app_icon, web_icon, app_group, link_type, link_url, open_mode, is_show, is_default, sort, group_name, group_icon, grid_style, list_style, pc_show, app_show, title, brief_intro, display_diagram, background_image, img, img1, img2, app_list, user_list, dept_list, role_list, effective_user, effective_dept, effective_role, content, tenant_id, create_by, create_time, update_by, update_time, del_flag FROM sys_app_business_config WHERE id = #{id} AND del_flag = 0")
    AppBusinessConfig selectById(@Param("id") Long id);
    @Update("UPDATE sys_app_business_config SET del_flag = 1 WHERE id = #{id}")
    int deleteById(@Param("id") Long id);
}
