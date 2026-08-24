package org.flowengine.admin.infrastructure.business.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.admin.domain.model.business.entity.AddressSetting;

import java.util.List;

/**
 * 通讯录整体配置 Mapper
 *
 * @author 陈伟华
 */
@Mapper
public interface AddressSettingMapper extends BaseMapper<AddressSetting> {

    @Select("""
        SELECT id, config_key, data_level, user_ids, user_names,
               tenant_id, create_by, create_time, update_by, update_time, del_flag
        FROM sys_address_setting
        WHERE del_flag = 0 AND config_key = #{configKey}
        """)
    AddressSetting selectByConfigKey(@Param("configKey") String configKey);

    @Select("""
        SELECT id, config_key, data_level, user_ids, user_names,
               tenant_id, create_by, create_time, update_by, update_time, del_flag
        FROM sys_address_setting
        WHERE del_flag = 0
        ORDER BY config_key
        """)
    List<AddressSetting> selectAll();
}