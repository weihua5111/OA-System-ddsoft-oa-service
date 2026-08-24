package org.flowengine.admin.infrastructure.business.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.apache.ibatis.annotations.Insert;
import org.flowengine.admin.domain.model.business.entity.InterfaceConfig;

import java.util.List;

/**
 * 接口/SQL配置Mapper接口
 */
@Mapper
public interface InterfaceConfigMapper extends BaseMapper<InterfaceConfig> {

    /**
     * 根据配置类型查询
     */
    @Select("""
        SELECT id, config_name, config_type, is_enabled,
               api_url, api_method, api_headers, api_params, api_body, api_response_mapping,
               db_connection, sql_content, sql_params, sql_timeout, sql_max_rows,
               http_url, http_method, http_headers, http_body, http_timeout,
               auth_type, auth_username, auth_password, auth_token, auth_api_key,
               response_type, cache_enabled, cache_ttl,
               test_params, last_test_time, last_test_result,
               allowed_users, usage_count, content, sort, tenant_id,
               create_by, create_time, update_by, update_time, del_flag
        FROM sys_interface_config
        WHERE del_flag = 0 AND config_type = #{configType}
        ORDER BY sort, create_time DESC
        """)
    List<InterfaceConfig> selectByConfigType(@Param("configType") String configType);

    /**
     * 查询已启用的配置
     */
    @Select("""
        SELECT id, config_name, config_type, is_enabled,
               api_url, api_method, api_headers, api_params, api_body, api_response_mapping,
               db_connection, sql_content, sql_params, sql_timeout, sql_max_rows,
               http_url, http_method, http_headers, http_body, http_timeout,
               auth_type, auth_username, auth_password, auth_token, auth_api_key,
               response_type, cache_enabled, cache_ttl,
               test_params, last_test_time, last_test_result,
               allowed_users, usage_count, content, sort, tenant_id,
               create_by, create_time, update_by, update_time, del_flag
        FROM sys_interface_config
        WHERE del_flag = 0 AND is_enabled = '1'
        ORDER BY sort, create_time DESC
        """)
    List<InterfaceConfig> selectEnabled();

    /**
     * 根据ID查询
     */
    @Select("""
        SELECT id, config_name, config_type, is_enabled,
               api_url, api_method, api_headers, api_params, api_body, api_response_mapping,
               db_connection, sql_content, sql_params, sql_timeout, sql_max_rows,
               http_url, http_method, http_headers, http_body, http_timeout,
               auth_type, auth_username, auth_password, auth_token, auth_api_key,
               response_type, cache_enabled, cache_ttl,
               test_params, last_test_time, last_test_result,
               allowed_users, usage_count, content, sort, tenant_id,
               create_by, create_time, update_by, update_time, del_flag
        FROM sys_interface_config
        WHERE id = #{id} AND del_flag = 0
        """)
    InterfaceConfig selectById(@Param("id") Long id);

    /**
     * 逻辑删除
     */
    @Update("UPDATE sys_interface_config SET del_flag = 1 WHERE id = #{id}")
    int deleteById(@Param("id") Long id);

    /**
     * 增加使用次数
     */
    @Update("UPDATE sys_interface_config SET usage_count = usage_count + 1 WHERE id = #{id}")
    int incrementUsageCount(@Param("id") Long id);

    /**
     * 更新测试结果
     */
    @Update("UPDATE sys_interface_config SET last_test_time = CURRENT_TIMESTAMP, last_test_result = #{result} WHERE id = #{id}")
    int updateTestResult(@Param("id") Long id, @Param("result") String result);
}
