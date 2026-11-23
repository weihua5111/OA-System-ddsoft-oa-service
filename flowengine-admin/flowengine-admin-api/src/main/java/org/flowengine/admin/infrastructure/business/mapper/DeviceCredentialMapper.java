package org.flowengine.admin.infrastructure.business.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.admin.domain.model.business.entity.DeviceCredential;

/**
 * 官方客户端设备凭据 Mapper（20261121-chenweihua）。
 */
@Mapper
public interface DeviceCredentialMapper extends BaseMapper<DeviceCredential> {

    @Select("""
        SELECT id, device_key_id, user_id, public_key, key_fp, signer_fp, device_fp,
               status, expire_time, tenant_id, create_time, update_time, del_flag
        FROM sys_device_credential
        WHERE device_key_id = #{deviceKeyId} AND del_flag = '0'
        LIMIT 1
        """)
    DeviceCredential selectByKeyId(@Param("deviceKeyId") String deviceKeyId);

    @Update("""
        UPDATE sys_device_credential
        SET status = #{status}, update_time = now()
        WHERE device_key_id = #{deviceKeyId} AND del_flag = '0'
        """)
    int updateStatus(@Param("deviceKeyId") String deviceKeyId, @Param("status") String status);
}
