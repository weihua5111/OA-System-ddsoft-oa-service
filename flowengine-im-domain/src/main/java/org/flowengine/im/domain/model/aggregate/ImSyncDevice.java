package org.flowengine.im.domain.model.aggregate;

import org.flowengine.im.domain.model.value.DeviceType;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * IM synchronization device aggregate root
 * <p>
 * Domain aggregate for managing user devices for cloud synchronization
 *
 * @author 陈伟华
 * @date 2026-05-10
 */
public class ImSyncDevice implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String deviceId;
    private Long userId;
    private String deviceName;
    private String deviceType;
    private String deviceVersion;
    private LocalDateTime lastActiveTime;
    private LocalDateTime lastSyncTime;
    private Boolean isOnline;
    private String clientIp;
    private String osVersion;
    private String appVersion;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;

    public ImSyncDevice() {}

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getDeviceId() {
        return deviceId;
    }

    public void setDeviceId(String deviceId) {
        this.deviceId = deviceId;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getDeviceName() {
        return deviceName;
    }

    public void setDeviceName(String deviceName) {
        this.deviceName = deviceName;
    }

    public String getDeviceType() {
        return deviceType;
    }

    public void setDeviceType(String deviceType) {
        this.deviceType = deviceType;
    }

    public String getDeviceVersion() {
        return deviceVersion;
    }

    public void setDeviceVersion(String deviceVersion) {
        this.deviceVersion = deviceVersion;
    }

    public LocalDateTime getLastActiveTime() {
        return lastActiveTime;
    }

    public void setLastActiveTime(LocalDateTime lastActiveTime) {
        this.lastActiveTime = lastActiveTime;
    }

    public LocalDateTime getLastSyncTime() {
        return lastSyncTime;
    }

    public void setLastSyncTime(LocalDateTime lastSyncTime) {
        this.lastSyncTime = lastSyncTime;
    }

    public Boolean getIsOnline() {
        return isOnline;
    }

    public void setIsOnline(Boolean isOnline) {
        this.isOnline = isOnline;
    }

    public String getClientIp() {
        return clientIp;
    }

    public void setClientIp(String clientIp) {
        this.clientIp = clientIp;
    }

    public String getOsVersion() {
        return osVersion;
    }

    public void setOsVersion(String osVersion) {
        this.osVersion = osVersion;
    }

    public String getAppVersion() {
        return appVersion;
    }

    public void setAppVersion(String appVersion) {
        this.appVersion = appVersion;
    }

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }

    public LocalDateTime getUpdateTime() {
        return updateTime;
    }

    public void setUpdateTime(LocalDateTime updateTime) {
        this.updateTime = updateTime;
    }

    public DeviceType getDeviceTypeEnum() {
        return DeviceType.fromCode(this.deviceType);
    }

    public boolean isOnline() {
        return this.isOnline != null && this.isOnline;
    }

    public void updateHeartbeat() {
        this.lastActiveTime = LocalDateTime.now();
        this.isOnline = true;
    }

    public void markOffline() {
        this.isOnline = false;
        this.updateTime = LocalDateTime.now();
    }

    public void updateSyncTime() {
        this.lastSyncTime = LocalDateTime.now();
        this.lastActiveTime = LocalDateTime.now();
    }

    public static ImSyncDevice register(Long userId, String deviceId, String deviceName,
                                       String deviceType, String deviceVersion) {
        ImSyncDevice device = new ImSyncDevice();
        device.userId = userId;
        device.deviceId = deviceId;
        device.deviceName = deviceName;
        device.deviceType = deviceType;
        device.deviceVersion = deviceVersion;
        device.isOnline = true;
        device.lastActiveTime = LocalDateTime.now();
        device.lastSyncTime = LocalDateTime.now();
        device.createTime = LocalDateTime.now();
        return device;
    }
}
