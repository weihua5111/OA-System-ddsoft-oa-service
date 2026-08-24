package org.flowengine.filemanager.infrastructure.filemanager.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 20260328-陈伟华-文件回收站 PO
 */
@Data
@TableName("fe_file_manager_recycle")
public class FeFileManagerRecyclePO implements Serializable {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long fileId;

    private String fileName;

    private Long fileSize;

    private String fileType;

    private String fileHref;

    private Integer fileFloor;

    private String filePath;

    private LocalDateTime recycleTime;

    private LocalDateTime expireTime;

    private String deleteBy;

    private String tenantCode;

    // Lombok @Data 手动生成方法
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    
    public Long getFileId() { return fileId; }
    public void setFileId(Long fileId) { this.fileId = fileId; }
    
    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }
    
    public Long getFileSize() { return fileSize; }
    public void setFileSize(Long fileSize) { this.fileSize = fileSize; }
    
    public String getFileType() { return fileType; }
    public void setFileType(String fileType) { this.fileType = fileType; }
    
    public String getFileHref() { return fileHref; }
    public void setFileHref(String fileHref) { this.fileHref = fileHref; }
    
    public Integer getFileFloor() { return fileFloor; }
    public void setFileFloor(Integer fileFloor) { this.fileFloor = fileFloor; }
    
    public String getFilePath() { return filePath; }
    public void setFilePath(String filePath) { this.filePath = filePath; }
    
    public LocalDateTime getRecycleTime() { return recycleTime; }
    public void setRecycleTime(LocalDateTime recycleTime) { this.recycleTime = recycleTime; }
    
    public LocalDateTime getExpireTime() { return expireTime; }
    public void setExpireTime(LocalDateTime expireTime) { this.expireTime = expireTime; }
    
    public String getDeleteBy() { return deleteBy; }
    public void setDeleteBy(String deleteBy) { this.deleteBy = deleteBy; }
    
    public String getTenantCode() { return tenantCode; }
    public void setTenantCode(String tenantCode) { this.tenantCode = tenantCode; }
    
    @Override
    public String toString() {
        return "FeFileManagerRecyclePO{id=" + id + ", fileId=" + fileId + ", fileName='" + fileName + "'}";
    }
    
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof FeFileManagerRecyclePO)) return false;
        FeFileManagerRecyclePO that = (FeFileManagerRecyclePO) o;
        return id != null && id.equals(that.id);
    }
    
    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}