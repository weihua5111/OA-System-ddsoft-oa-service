package org.flowengine.admin.infrastructure.business.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.*;
import org.flowengine.admin.domain.model.business.entity.IMSettings;
import java.util.List;

@Mapper
public interface IMSettingsMapper extends BaseMapper<IMSettings> {
    @Select("SELECT id, config_type, config_name, is_enabled, background_type, background_image, background_color, left_bubble_color, left_bubble_text, right_bubble_color, right_bubble_text, logo_image, robot_image, reception_list, help_enabled, selected_app, origin_marking, is_open_column, column_id, column_name, is_history, is_no_login, virtual_user_id, virtual_photo, send_max, resp_max, condition_type, condition_day, condition_talk, judge_type, word_content, menus, datas, applications, flows, articles, files, meeting, functions, match_type, match_keyword, reply_type, click_count, stat_count, against_count, priority_level, reply_content, reply_expand, prompt_keyword, prompt_content, prompt_enabled, effective_user, effective_dept, effective_role, content, sort, tenant_id, create_by, create_time, update_by, update_time, del_flag FROM sys_im_settings WHERE del_flag = '0' AND config_type = #{configType} ORDER BY sort, create_time DESC")
    List<IMSettings> selectByConfigType(@Param("configType") String configType);
    @Select("SELECT id, config_type, config_name, is_enabled, background_type, background_image, background_color, left_bubble_color, left_bubble_text, right_bubble_color, right_bubble_text, logo_image, robot_image, reception_list, help_enabled, selected_app, origin_marking, is_open_column, column_id, column_name, is_history, is_no_login, virtual_user_id, virtual_photo, send_max, resp_max, condition_type, condition_day, condition_talk, judge_type, word_content, menus, datas, applications, flows, articles, files, meeting, functions, match_type, match_keyword, reply_type, click_count, stat_count, against_count, priority_level, reply_content, reply_expand, prompt_keyword, prompt_content, prompt_enabled, effective_user, effective_dept, effective_role, content, sort, tenant_id, create_by, create_time, update_by, update_time, del_flag FROM sys_im_settings WHERE del_flag = '0' AND is_enabled = '1' ORDER BY sort")
    List<IMSettings> selectEnabled();
    @Select("SELECT id, config_type, config_name, is_enabled, background_type, background_image, background_color, left_bubble_color, left_bubble_text, right_bubble_color, right_bubble_text, logo_image, robot_image, reception_list, help_enabled, selected_app, origin_marking, is_open_column, column_id, column_name, is_history, is_no_login, virtual_user_id, virtual_photo, send_max, resp_max, condition_type, condition_day, condition_talk, judge_type, word_content, menus, datas, applications, flows, articles, files, meeting, functions, match_type, match_keyword, reply_type, click_count, stat_count, against_count, priority_level, reply_content, reply_expand, prompt_keyword, prompt_content, prompt_enabled, effective_user, effective_dept, effective_role, content, sort, tenant_id, create_by, create_time, update_by, update_time, del_flag FROM sys_im_settings WHERE id = #{id} AND del_flag = '0'")
    IMSettings selectById(@Param("id") Long id);
    @Update("UPDATE sys_im_settings SET del_flag = '1' WHERE id = #{id}")
    int deleteById(@Param("id") Long id);
}
