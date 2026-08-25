package org.flowengine.filemanager.infrastructure.filemanager.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 20260603-文件阅读记录 PO
 */
@Data
@TableName("fe_file_reading_record")
public class FeFileReadingRecordPO implements Serializable {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long fileId;

    private String fileName;

    private String fileType;

    private String userId;

    private String userName;

    private LocalDateTime readStartTime;

    private LocalDateTime readEndTime;

    private Integer readDuration;

    private String ipAddress;

    private String deviceType;

    private String readStatus;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    private String delFlag;

    private String tenantCode;

    public static final String STATUS_START = "1";
    public static final String STATUS_PAUSE = "2";
    public static final String STATUS_COMPLETE = "3";

    // Lombok @Data 手动生成方法
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getFileId() { return fileId; }
    public void setFileId(Long fileId) { this.fileId = fileId; }

    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }

    public String getFileType() { return fileType; }
    public void setFileType(String fileType) { this.fileType = fileType; }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }

    public String getUserName() { return userName; }
    public void setUserName(String userName) { this.userName = userName; }

    public LocalDateTime getReadStartTime() { return readStartTime; }
    public void setReadStartTime(LocalDateTime readStartTime) { this.readStartTime = readStartTime; }

    public LocalDateTime getReadEndTime() { return readEndTime; }
    public void setReadEndTime(LocalDateTime readEndTime) { this.readEndTime = readEndTime; }

    public Integer getReadDuration() { return readDuration; }
    public void setReadDuration(Integer readDuration) { this.readDuration = readDuration; }

    public String getIpAddress() { return ipAddress; }
    public void setIpAddress(String ipAddress) { this.ipAddress = ipAddress; }

    public String getDeviceType() { return deviceType; }
    public void setDeviceType(String deviceType) { this.deviceType = deviceType; }

    public String getReadStatus() { return readStatus; }
    public void setReadStatus(String readStatus) { this.readStatus = readStatus; }

    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }

    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }

    public String getUpdateBy() { return updateBy; }
    public void setUpdateBy(String updateBy) { this.updateBy = updateBy; }

    public LocalDateTime getUpdateTime() { return updateTime; }
    public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }

    public String getTenantCode() { return tenantCode; }
    public void setTenantCode(String tenantCode) { this.tenantCode = tenantCode; }

    @Override
    public String toString() {
        return "FeFileReadingRecordPO{id=" + id + ", fileId=" + fileId + ", userId='" + userId + "', readStatus='" + readStatus + "'}";
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof FeFileReadingRecordPO)) return false;
        FeFileReadingRecordPO that = (FeFileReadingRecordPO) o;
        return id != null && id.equals(that.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
