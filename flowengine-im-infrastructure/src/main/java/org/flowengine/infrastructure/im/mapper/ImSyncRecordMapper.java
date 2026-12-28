package org.flowengine.infrastructure.im.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.infrastructure.im.po.ImSyncRecordPO;

import java.util.List;

/**
 * Synchronization record Mapper
 *
 */
@Mapper
public interface ImSyncRecordMapper extends BaseMapper<ImSyncRecordPO> {

    ImSyncRecordPO selectById(@Param("syncId") Long syncId);

    List<ImSyncRecordPO> selectByUserId(@Param("userId") Long userId);

    List<ImSyncRecordPO> selectByUserIdAndDeviceId(@Param("userId") Long userId, @Param("deviceId") String deviceId);

    List<ImSyncRecordPO> selectByUserIdAndSyncType(@Param("userId") Long userId, @Param("syncType") String syncType);

    ImSyncRecordPO selectLatestByUserIdAndDeviceId(@Param("userId") Long userId, @Param("deviceId") String deviceId);

    int deleteOldRecords(@Param("retentionDays") int retentionDays);

    /** 20261227-chenweihua：im_sync_record.user_id 是 bigint，参数类型与列对齐。 */
    int deleteByUserIdAndDeviceId(@Param("userId") Long userId, @Param("deviceId") String deviceId);

    // 原 selectPublicKeyByUserId / selectPublicKeysByUserIds 两个公钥查询已删除。
    //
    // 【为什么删而不是修 SQL】两者都过滤 del_flag = 0，而线上 im_sync_record 的 12 列里
    // 根本没有 del_flag（真实列：sync_id / user_id / device_id / session_type /
    // last_sync_msg_id / last_sync_time / sync_status / sync_type / sync_data /
    // error_message / create_time / tenant_id）。也就是说这两条 SQL 从写下那天起就没执行成功过。
    //
    // 【为什么零调用方也要删】公钥读写在 P1-5 已迁到 im_user_public_key 专表，
    // 由 ImCloudSyncService + ImUserPublicKeyMapper 承担。留着只会诱导后来者
    // 从「同步记录表」捞公钥 —— 那是本轮 P1-5 修复掉的错误数据模型本身。
}
