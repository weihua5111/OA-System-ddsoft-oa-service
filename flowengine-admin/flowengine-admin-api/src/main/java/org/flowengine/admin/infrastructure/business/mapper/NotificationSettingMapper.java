package org.flowengine.admin.infrastructure.business.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.admin.domain.model.business.entity.NotificationSetting;

import java.util.List;

/**
 * 通知设置Mapper接口
 */
@Mapper
public interface NotificationSettingMapper extends BaseMapper<NotificationSetting> {

    /**
     * 根据配置类型查询
     */
    @Select("""
        SELECT id, config_name, config_type, effective_user, effective_dept, effective_role,
               is_enabled, desktop_notify_enabled, desktop_notify_sound, desktop_notify_badge,
               email_enabled, email_address, email_filter_keywords,
               sms_enabled, sms_phone, sms_filter_keywords,
               dnd_enabled, dnd_start_time, dnd_end_time, dnd_allow_important,
               filter_enabled, filter_keywords, filter_action, silence_keywords,
               notify_types, notify_priority, content, sort, tenant_id,
               create_by, create_time, update_by, update_time, del_flag
        FROM sys_notification_setting
        WHERE del_flag = 0 AND config_type = #{configType}
        ORDER BY sort, create_time DESC
        """)
    List<NotificationSetting> selectByConfigType(@Param("configType") String configType);

    /**
     * 查询已启用的配置
     */
    @Select("""
        SELECT id, config_name, config_type, effective_user, effective_dept, effective_role,
               is_enabled, desktop_notify_enabled, desktop_notify_sound, desktop_notify_badge,
               email_enabled, email_address, email_filter_keywords,
               sms_enabled, sms_phone, sms_filter_keywords,
               dnd_enabled, dnd_start_time, dnd_end_time, dnd_allow_important,
               filter_enabled, filter_keywords, filter_action, silence_keywords,
               notify_types, notify_priority, content, sort, tenant_id,
               create_by, create_time, update_by, update_time, del_flag
        FROM sys_notification_setting
        WHERE del_flag = 0 AND is_enabled = '1'
        ORDER BY sort, create_time DESC
        """)
    List<NotificationSetting> selectEnabled();

    /**
     * 根据ID查询
     */
    @Select("""
        SELECT id, config_name, config_type, effective_user, effective_dept, effective_role,
               is_enabled, desktop_notify_enabled, desktop_notify_sound, desktop_notify_badge,
               email_enabled, email_address, email_filter_keywords,
               sms_enabled, sms_phone, sms_filter_keywords,
               dnd_enabled, dnd_start_time, dnd_end_time, dnd_allow_important,
               filter_enabled, filter_keywords, filter_action, silence_keywords,
               notify_types, notify_priority, content, sort, tenant_id,
               create_by, create_time, update_by, update_time, del_flag
        FROM sys_notification_setting
        WHERE id = #{id} AND del_flag = 0
        """)
    NotificationSetting selectById(@Param("id") Long id);

    /**
     * 逻辑删除
     */
    @Update("UPDATE sys_notification_setting SET del_flag = 1 WHERE id = #{id}")
    int deleteById(@Param("id") Long id);
}
