package org.flowengine.filemanager.infrastructure.filemanager.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 20260401-文件操作记录 PO
 * 对应oa-jees…系统：FileRecordVo
 */
@Data
@TableName("fe_file_record")
public class FeFileRecordPO implements Serializable {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long fileId;

    private String fileName;

    private String fileType;

    private String fileFullPath;

    private String recordType;

    private String recordInfo;

    private String ip;

    private String device;

    private String operationUserId;

    private String operationUserName;

    private Long fileParentId;

    private Integer logFloor;

    private Long logParentId;

    private String openLogType;

    private String editLogType;

    private String pasteLogType;

    private String delLogType;

    private String readFlag;

    private LocalDateTime readTime;

    // ✅ 20260604-100%对齐：目标文件名称（用于目录日志显示 #目标文件名称#）
    private String fileShowName;

    private String tenantCode;

    private String delFlag;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    // Lombok @Data 手动生成方法
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    
    public Long getFileId() { return fileId; }
    public void setFileId(Long fileId) { this.fileId = fileId; }
    
    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }
    
    public String getFileType() { return fileType; }
    public void setFileType(String fileType) { this.fileType = fileType; }
    
    public String getFileFullPath() { return fileFullPath; }
    public void setFileFullPath(String fileFullPath) { this.fileFullPath = fileFullPath; }
    
    public String getRecordType() { return recordType; }
    public void setRecordType(String recordType) { this.recordType = recordType; }
    
    public String getRecordInfo() { return recordInfo; }
    public void setRecordInfo(String recordInfo) { this.recordInfo = recordInfo; }
    
    public String getIp() { return ip; }
    public void setIp(String ip) { this.ip = ip; }
    
    public String getDevice() { return device; }
    public void setDevice(String device) { this.device = device; }
    
    public String getOperationUserId() { return operationUserId; }
    public void setOperationUserId(String operationUserId) { this.operationUserId = operationUserId; }
    
    public String getOperationUserName() { return operationUserName; }
    public void setOperationUserName(String operationUserName) { this.operationUserName = operationUserName; }
    
    public Long getFileParentId() { return fileParentId; }
    public void setFileParentId(Long fileParentId) { this.fileParentId = fileParentId; }
    
    public Integer getLogFloor() { return logFloor; }
    public void setLogFloor(Integer logFloor) { this.logFloor = logFloor; }
    
    public Long getLogParentId() { return logParentId; }
    public void setLogParentId(Long logParentId) { this.logParentId = logParentId; }
    
    public String getOpenLogType() { return openLogType; }
    public void setOpenLogType(String openLogType) { this.openLogType = openLogType; }
    
    public String getEditLogType() { return editLogType; }
    public void setEditLogType(String editLogType) { this.editLogType = editLogType; }
    
    public String getPasteLogType() { return pasteLogType; }
    public void setPasteLogType(String pasteLogType) { this.pasteLogType = pasteLogType; }
    
    public String getDelLogType() { return delLogType; }
    public void setDelLogType(String delLogType) { this.delLogType = delLogType; }
    
    public String getReadFlag() { return readFlag; }
    public void setReadFlag(String readFlag) { this.readFlag = readFlag; }
    
    public LocalDateTime getReadTime() { return readTime; }
    public void setReadTime(LocalDateTime readTime) { this.readTime = readTime; }

    // ✅ 20260604-100%对齐：目标文件名称getter/setter
    public String getFileShowName() { return fileShowName; }
    public void setFileShowName(String fileShowName) { this.fileShowName = fileShowName; }

    public String getTenantCode() { return tenantCode; }
    public void setTenantCode(String tenantCode) { this.tenantCode = tenantCode; }
    
    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
    
    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }
    
    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
    
    public String getUpdateBy() { return updateBy; }
    public void setUpdateBy(String updateBy) { this.updateBy = updateBy; }
    
    public LocalDateTime getUpdateTime() { return updateTime; }
    public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }
    
    @Override
    public String toString() {
        return "FeFileRecordPO{id=" + id + ", fileId=" + fileId + ", fileName='" + fileName + "', recordType='" + recordType + "'}";
    }
    
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof FeFileRecordPO)) return false;
        FeFileRecordPO that = (FeFileRecordPO) o;
        return id != null && id.equals(that.id);
    }
    
    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}