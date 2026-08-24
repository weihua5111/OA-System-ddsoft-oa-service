package org.flowengine.admin.infrastructure.business.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.admin.domain.model.business.entity.AddressPermission;

import java.util.List;

/**
 * 通讯录权限Mapper接口
 */
@Mapper
public interface AddressPermissionMapper extends BaseMapper<AddressPermission> {

    /**
     * 根据配置类型查询
     */
    @Select("""
        SELECT id, config_name, config_type, permission_action, is_enabled,
               effective_user, effective_dept, effective_role,
               scope_type, scope_dept_ids, scope_user_ids,
               view_all_fields, view_fields, hidden_fields,
               edit_all_fields, edit_fields,
               export_enabled, print_enabled, share_enabled,
               max_view_count, max_export_count,
               content, sort, tenant_id, create_by, create_time, update_by, update_time, del_flag
        FROM sys_address_permission
        WHERE del_flag = 0 AND config_type = #{configType}
        ORDER BY sort, create_time DESC
        """)
    List<AddressPermission> selectByConfigType(@Param("configType") String configType);

    /**
     * 查询已启用的配置
     */
    @Select("""
        SELECT id, config_name, config_type, permission_action, is_enabled,
               effective_user, effective_dept, effective_role,
               scope_type, scope_dept_ids, scope_user_ids,
               view_all_fields, view_fields, hidden_fields,
               edit_all_fields, edit_fields,
               export_enabled, print_enabled, share_enabled,
               max_view_count, max_export_count,
               content, sort, tenant_id, create_by, create_time, update_by, update_time, del_flag
        FROM sys_address_permission
        WHERE del_flag = 0 AND is_enabled = '1'
        ORDER BY sort, create_time DESC
        """)
    List<AddressPermission> selectEnabled();

    /**
     * 根据ID查询
     */
    @Select("""
        SELECT id, config_name, config_type, permission_action, is_enabled,
               effective_user, effective_dept, effective_role,
               scope_type, scope_dept_ids, scope_user_ids,
               view_all_fields, view_fields, hidden_fields,
               edit_all_fields, edit_fields,
               export_enabled, print_enabled, share_enabled,
               max_view_count, max_export_count,
               content, sort, tenant_id, create_by, create_time, update_by, update_time, del_flag
        FROM sys_address_permission
        WHERE id = #{id} AND del_flag = 0
        """)
    AddressPermission selectById(@Param("id") Long id);

    /**
     * 逻辑删除
     */
    @Update("UPDATE sys_address_permission SET del_flag = 1 WHERE id = #{id}")
    int deleteById(@Param("id") Long id);
}
