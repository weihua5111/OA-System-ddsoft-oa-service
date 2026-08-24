package org.flowengine.admin.infrastructure.business.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.admin.domain.model.business.entity.DeviceLicense;

import java.util.List;

/**
 * 设备许可Mapper接口
 */
@Mapper
public interface DeviceLicenseMapper extends BaseMapper<DeviceLicense> {

    /**
     * 根据许可类型查询
     */
    @Select("""
        SELECT id, license_type, license_name, device_name, device_id, device_info,
               mac_address, ip_address, effective_start, effective_end,
               max_devices, current_devices, is_enabled,
               restrict_by_role, restrict_by_user, restrict_by_dept,
               role_ids, user_ids, dept_ids, whitelist, blacklist,
               content, sort, tenant_id, create_by, create_time, update_by, update_time, del_flag
        FROM sys_device_license
        WHERE del_flag = 0 AND license_type = #{licenseType}
        ORDER BY sort, create_time DESC
        """)
    List<DeviceLicense> selectByLicenseType(@Param("licenseType") String licenseType);

    /**
     * 查询已启用的许可
     */
    @Select("""
        SELECT id, license_type, license_name, device_name, device_id, device_info,
               mac_address, ip_address, effective_start, effective_end,
               max_devices, current_devices, is_enabled,
               restrict_by_role, restrict_by_user, restrict_by_dept,
               role_ids, user_ids, dept_ids, whitelist, blacklist,
               content, sort, tenant_id, create_by, create_time, update_by, update_time, del_flag
        FROM sys_device_license
        WHERE del_flag = 0 AND is_enabled = '1'
        ORDER BY sort, create_time DESC
        """)
    List<DeviceLicense> selectEnabled();

    /**
     * 根据ID查询
     */
    @Select("""
        SELECT id, license_type, license_name, device_name, device_id, device_info,
               mac_address, ip_address, effective_start, effective_end,
               max_devices, current_devices, is_enabled,
               restrict_by_role, restrict_by_user, restrict_by_dept,
               role_ids, user_ids, dept_ids, whitelist, blacklist,
               content, sort, tenant_id, create_by, create_time, update_by, update_time, del_flag
        FROM sys_device_license
        WHERE id = #{id} AND del_flag = 0
        """)
    DeviceLicense selectById(@Param("id") Long id);

    /**
     * 逻辑删除
     */
    @Update("UPDATE sys_device_license SET del_flag = 1 WHERE id = #{id}")
    int deleteById(@Param("id") Long id);

    /**
     * 增加设备计数
     */
    @Update("UPDATE sys_device_license SET current_devices = current_devices + 1 WHERE id = #{id}")
    int incrementDeviceCount(@Param("id") Long id);

    /**
     * 减少设备计数
     */
    @Update("UPDATE sys_device_license SET current_devices = GREATEST(current_devices - 1, 0) WHERE id = #{id}")
    int decrementDeviceCount(@Param("id") Long id);

    /**
     * 根据设备ID查询
     */
    @Select("""
        SELECT id, license_type, license_name, device_name, device_id, device_info,
               mac_address, ip_address, effective_start, effective_end,
               max_devices, current_devices, is_enabled,
               restrict_by_role, restrict_by_user, restrict_by_dept,
               role_ids, user_ids, dept_ids, whitelist, blacklist,
               content, sort, tenant_id, create_by, create_time, update_by, update_time, del_flag
        FROM sys_device_license
        WHERE del_flag = 0 AND device_id = #{deviceId}
        ORDER BY create_time DESC
        """)
    List<DeviceLicense> selectByDeviceId(@Param("deviceId") String deviceId);
}
