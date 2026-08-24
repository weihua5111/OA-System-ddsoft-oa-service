package org.flowengine.infrastructure.im.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.infrastructure.im.po.ImSyncRecordPO;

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

    int deleteByUserIdAndDeviceId(@Param("userId") String userId, @Param("deviceId") String deviceId);

    @Select("SELECT * FROM im_sync_record WHERE user_id = #{userId} AND sync_type = 'PUBLIC_KEY' AND del_flag = 0 LIMIT 1")
    ImSyncRecordPO selectPublicKeyByUserId(@Param("userId") String userId);

    @Select("<script>SELECT * FROM im_sync_record WHERE user_id IN <foreach collection='userIds' item='id' open='(' separator=',' close=')'>#{id}</foreach> AND sync_type = 'PUBLIC_KEY' AND del_flag = 0</script>")
    List<ImSyncRecordPO> selectPublicKeysByUserIds(@Param("userIds") List<String> userIds);
}
