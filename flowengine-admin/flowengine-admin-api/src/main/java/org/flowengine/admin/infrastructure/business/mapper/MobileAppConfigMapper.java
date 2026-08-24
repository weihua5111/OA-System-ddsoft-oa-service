package org.flowengine.admin.infrastructure.business.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.admin.domain.model.business.entity.MobileAppConfig;

/**
 * 移动端整体配置 Mapper
 *
 * @author 陈伟华
 */
@Mapper
public interface MobileAppConfigMapper extends BaseMapper<MobileAppConfig> {

    @Select("""
        SELECT id, enable_push, enable_location, enable_camera, enable_microphone,
               auto_download, wifi_only_download, cache_size,
               tenant_id, create_by, create_time, update_by, update_time, del_flag
        FROM sys_mobile_app_config
        WHERE del_flag = 0
        ORDER BY id ASC
        LIMIT 1
        """)
    MobileAppConfig selectSingleton();

    @Update("""
        UPDATE sys_mobile_app_config
        SET enable_push = #{enablePush},
            enable_location = #{enableLocation},
            enable_camera = #{enableCamera},
            enable_microphone = #{enableMicrophone},
            auto_download = #{autoDownload},
            wifi_only_download = #{wifiOnlyDownload},
            cache_size = #{cacheSize},
            update_time = CURRENT_TIMESTAMP
        WHERE del_flag = 0
        """)
    int updateSingleton(MobileAppConfig entity);
}