package org.flowengine.im.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.im.infrastructure.persistence.po.ImSyncRecordPO;

import java.util.List;

/**
 * Synchronization record Mapper
 *
 * @author 陈伟华
 * @date 2026-05-10
 */
@Mapper
public interface ImSyncRecordMapper extends BaseMapper<ImSyncRecordPO> {

    ImSyncRecordPO selectById(@Param("syncId") Long syncId);

    List<ImSyncRecordPO> selectByUserId(@Param("userId") Long userId);

    List<ImSyncRecordPO> selectByUserIdAndDeviceId(@Param("userId") Long userId, @Param("deviceId") String deviceId);

    List<ImSyncRecordPO> selectByUserIdAndSyncType(@Param("userId") Long userId, @Param("syncType") String syncType);

    ImSyncRecordPO selectLatestByUserIdAndDeviceId(@Param("userId") Long userId, @Param("deviceId") String deviceId);

    int deleteOldRecords(@Param("retentionDays") int retentionDays);

    int deleteByUserIdAndDeviceId(@Param("userId") Long userId, @Param("deviceId") String deviceId);
}
