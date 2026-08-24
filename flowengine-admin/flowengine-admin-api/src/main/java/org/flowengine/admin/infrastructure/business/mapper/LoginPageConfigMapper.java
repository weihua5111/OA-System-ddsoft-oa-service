package org.flowengine.admin.infrastructure.business.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.admin.domain.model.business.entity.LoginPageConfig;

import java.util.List;

/**
 * 登录页配置Mapper接口
 */
@Mapper
public interface LoginPageConfigMapper extends BaseMapper<LoginPageConfig> {

    /**
     * 根据配置类型查询
     */
    @Select("""
        SELECT id, config_name, config_type, is_enabled,
               account_login_enabled, mobile_login_enabled, wx_login_enabled, qq_login_enabled,
               login_style, background_picture, background_video, background_color,
               logo_url, small_logo_url,
               title1, title2, title3, title1_align, title2_align,
               color1, color2, color3,
               company_name, company_logo, company_intro, company_link,
               copyright_text, icp_number,
               captcha_enabled, remember_me_enabled, forget_password_enabled, register_enabled,
               content, sort, tenant_id, create_by, create_time, update_by, update_time, del_flag
        FROM sys_login_page_config
        WHERE del_flag = 0 AND config_type = #{configType}
        ORDER BY sort, create_time DESC
        """)
    List<LoginPageConfig> selectByConfigType(@Param("configType") String configType);

    /**
     * 查询已启用的配置
     */
    @Select("""
        SELECT id, config_name, config_type, is_enabled,
               account_login_enabled, mobile_login_enabled, wx_login_enabled, qq_login_enabled,
               login_style, background_picture, background_video, background_color,
               logo_url, small_logo_url,
               title1, title2, title3, title1_align, title2_align,
               color1, color2, color3,
               company_name, company_logo, company_intro, company_link,
               copyright_text, icp_number,
               captcha_enabled, remember_me_enabled, forget_password_enabled, register_enabled,
               content, sort, tenant_id, create_by, create_time, update_by, update_time, del_flag
        FROM sys_login_page_config
        WHERE del_flag = 0 AND is_enabled = '1'
        ORDER BY sort, create_time DESC
        """)
    List<LoginPageConfig> selectEnabled();

    /**
     * 根据ID查询
     */
    @Select("""
        SELECT id, config_name, config_type, is_enabled,
               account_login_enabled, mobile_login_enabled, wx_login_enabled, qq_login_enabled,
               login_style, background_picture, background_video, background_color,
               logo_url, small_logo_url,
               title1, title2, title3, title1_align, title2_align,
               color1, color2, color3,
               company_name, company_logo, company_intro, company_link,
               copyright_text, icp_number,
               captcha_enabled, remember_me_enabled, forget_password_enabled, register_enabled,
               content, sort, tenant_id, create_by, create_time, update_by, update_time, del_flag
        FROM sys_login_page_config
        WHERE id = #{id} AND del_flag = 0
        """)
    LoginPageConfig selectById(@Param("id") Long id);

    /**
     * 逻辑删除
     */
    @Update("UPDATE sys_login_page_config SET del_flag = 1 WHERE id = #{id}")
    int deleteById(@Param("id") Long id);
}
