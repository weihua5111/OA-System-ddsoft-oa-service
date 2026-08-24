package org.flowengine.infrastructure.im.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import org.flowengine.im.domain.model.aggregate.ImSyncRecord;

import java.time.LocalDateTime;

/**
 * Synchronization record persistence object
 *
 * @author 陈伟华
 * @date 2026-05-10
 */
@Data
@TableName("im_sync_record")
public class ImSyncRecordPO {

    @TableId(type = IdType.AUTO)
    private Long syncId;

    private Long userId;

    private String deviceId;

    private String sessionType;

    private String lastSyncMsgId;

    private LocalDateTime lastSyncTime;

    private String syncStatus;

    private String syncType;

    private String syncData;

    private String errorMessage;

    private LocalDateTime createTime;

    public ImSyncRecord toDomain() {
        ImSyncRecord record = new ImSyncRecord();
        record.setSyncId(this.syncId);
        record.setUserId(this.userId);
        record.setDeviceId(this.deviceId);
        record.setSessionType(this.sessionType);
        record.setLastSyncMsgId(this.lastSyncMsgId);
        record.setLastSyncTime(this.lastSyncTime);
        record.setSyncStatus(this.syncStatus);
        record.setSyncType(this.syncType);
        record.setSyncData(this.syncData);
        record.setErrorMessage(this.errorMessage);
        record.setCreateTime(this.createTime);
        return record;
    }

    public static ImSyncRecordPO fromDomain(ImSyncRecord record) {
        ImSyncRecordPO po = new ImSyncRecordPO();
        po.setSyncId(record.getSyncId());
        po.setUserId(record.getUserId());
        po.setDeviceId(record.getDeviceId());
        po.setSessionType(record.getSessionType());
        po.setLastSyncMsgId(record.getLastSyncMsgId());
        po.setLastSyncTime(record.getLastSyncTime());
        po.setSyncStatus(record.getSyncStatus());
        po.setSyncType(record.getSyncType());
        po.setSyncData(record.getSyncData());
        po.setErrorMessage(record.getErrorMessage());
        po.setCreateTime(record.getCreateTime());
        return po;
    }

    public void preInsert() {
        this.lastSyncTime = LocalDateTime.now();
        this.createTime = LocalDateTime.now();
        if (this.syncStatus == null) {
            this.syncStatus = "SUCCESS";
        }
    }

    public void preUpdate() {
        this.lastSyncTime = LocalDateTime.now();
    }
}
