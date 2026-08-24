package org.flowengine.im.infrastructure.persistence.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;
import org.flowengine.im.domain.model.aggregate.ImSyncDevice;

import java.time.LocalDateTime;

/**
 * Synchronization device persistence object
 *
 * @author 陈伟华
 * @date 2026-05-10
 */
@Getter
@Setter
@TableName("im_sync_device")
public class ImSyncDevicePO {

    @TableId(type = IdType.AUTO)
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

    public ImSyncDevice toDomain() {
        ImSyncDevice device = new ImSyncDevice();
        device.setId(this.id);
        device.setDeviceId(this.deviceId);
        device.setUserId(this.userId);
        device.setDeviceName(this.deviceName);
        device.setDeviceType(this.deviceType);
        device.setDeviceVersion(this.deviceVersion);
        device.setLastActiveTime(this.lastActiveTime);
        device.setLastSyncTime(this.lastSyncTime);
        device.setIsOnline(this.isOnline);
        device.setClientIp(this.clientIp);
        device.setOsVersion(this.osVersion);
        device.setAppVersion(this.appVersion);
        device.setCreateTime(this.createTime);
        device.setUpdateTime(this.updateTime);
        return device;
    }

    public static ImSyncDevicePO fromDomain(ImSyncDevice device) {
        ImSyncDevicePO po = new ImSyncDevicePO();
        po.setId(device.getId());
        po.setDeviceId(device.getDeviceId());
        po.setUserId(device.getUserId());
        po.setDeviceName(device.getDeviceName());
        po.setDeviceType(device.getDeviceType());
        po.setDeviceVersion(device.getDeviceVersion());
        po.setLastActiveTime(device.getLastActiveTime());
        po.setLastSyncTime(device.getLastSyncTime());
        po.setIsOnline(device.getIsOnline());
        po.setClientIp(device.getClientIp());
        po.setOsVersion(device.getOsVersion());
        po.setAppVersion(device.getAppVersion());
        po.setCreateTime(device.getCreateTime());
        po.setUpdateTime(device.getUpdateTime());
        return po;
    }

    public void preInsert() {
        this.lastActiveTime = LocalDateTime.now();
        this.lastSyncTime = LocalDateTime.now();
        this.createTime = LocalDateTime.now();
        if (this.isOnline == null) {
            this.isOnline = true;
        }
    }

    public void preUpdate() {
        this.updateTime = LocalDateTime.now();
    }
}
