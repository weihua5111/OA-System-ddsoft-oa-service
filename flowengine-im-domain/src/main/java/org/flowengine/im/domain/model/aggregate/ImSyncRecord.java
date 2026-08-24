package org.flowengine.im.domain.model.aggregate;

import org.flowengine.im.domain.model.value.SyncStatus;
import org.flowengine.im.domain.model.value.SyncType;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * IM synchronization record aggregate root
 * <p>
 * Domain aggregate for managing synchronization records of user data (messages, sessions, contacts, settings)
 *
 * @author 陈伟华
 * @date 2026-05-10
 */
public class ImSyncRecord implements Serializable {

    private static final long serialVersionUID = 1L;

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

    public ImSyncRecord() {}

    public Long getSyncId() {
        return syncId;
    }

    public void setSyncId(Long syncId) {
        this.syncId = syncId;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getDeviceId() {
        return deviceId;
    }

    public void setDeviceId(String deviceId) {
        this.deviceId = deviceId;
    }

    public String getSessionType() {
        return sessionType;
    }

    public void setSessionType(String sessionType) {
        this.sessionType = sessionType;
    }

    public String getLastSyncMsgId() {
        return lastSyncMsgId;
    }

    public void setLastSyncMsgId(String lastSyncMsgId) {
        this.lastSyncMsgId = lastSyncMsgId;
    }

    public LocalDateTime getLastSyncTime() {
        return lastSyncTime;
    }

    public void setLastSyncTime(LocalDateTime lastSyncTime) {
        this.lastSyncTime = lastSyncTime;
    }

    public String getSyncStatus() {
        return syncStatus;
    }

    public void setSyncStatus(String syncStatus) {
        this.syncStatus = syncStatus;
    }

    public String getSyncType() {
        return syncType;
    }

    public void setSyncType(String syncType) {
        this.syncType = syncType;
    }

    public String getSyncData() {
        return syncData;
    }

    public void setSyncData(String syncData) {
        this.syncData = syncData;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }

    public SyncStatus getSyncStatusEnum() {
        return SyncStatus.fromCode(this.syncStatus);
    }

    public SyncType getSyncTypeEnum() {
        return SyncType.fromCode(this.syncType);
    }

    public void markAsSuccess() {
        this.syncStatus = SyncStatus.SUCCESS.code();
        this.lastSyncTime = LocalDateTime.now();
    }

    public void markAsFailed(String errorMessage) {
        this.syncStatus = SyncStatus.FAILED.code();
        this.errorMessage = errorMessage;
    }

    public boolean isSuccess() {
        return SyncStatus.SUCCESS.code().equals(this.syncStatus);
    }

    public boolean isFailed() {
        return SyncStatus.FAILED.code().equals(this.syncStatus);
    }

    public static ImSyncRecord create(Long userId, String deviceId, String syncType) {
        ImSyncRecord record = new ImSyncRecord();
        record.userId = userId;
        record.deviceId = deviceId;
        record.syncType = syncType;
        record.syncStatus = SyncStatus.PENDING.code();
        record.lastSyncTime = LocalDateTime.now();
        record.createTime = LocalDateTime.now();
        return record;
    }
}
