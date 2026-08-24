package org.flowengine.infrastructure.im.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.infrastructure.im.po.ImSyncDevicePO;

import java.util.List;

/**
 * Synchronization device Mapper
 *
 * @author 陈伟华
 * @date 2026-05-10
 */
@Mapper
public interface ImSyncDeviceMapper extends BaseMapper<ImSyncDevicePO> {

    ImSyncDevicePO selectByDeviceId(@Param("deviceId") String deviceId);

    List<ImSyncDevicePO> selectByUserId(@Param("userId") Long userId);

    ImSyncDevicePO selectByUserIdAndDeviceId(@Param("userId") Long userId, @Param("deviceId") String deviceId);

    int updateHeartbeat(@Param("deviceId") String deviceId);

    int markOffline(@Param("deviceId") String deviceId);

    int markAllOffline(@Param("userId") Long userId);

    int countOnlineByUserId(@Param("userId") Long userId);

    void deactivateOtherDevices(@Param("userId") String userId, @Param("currentDeviceId") String currentDeviceId);
}
