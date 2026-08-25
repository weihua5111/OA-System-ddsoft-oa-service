package org.flowengine.filemanager.infrastructure.filemanager.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 20260330-文件管理-分片上传记录 PO
 */
@Data
@TableName("fe_file_upload_slice")
public class FeFileUploadSlicePO implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private String uploadId;

    private String fileName;

    private Long fileSize;

    private String fileSuffix;

    private String fileType;

    private Integer sliceIndex;

    private Long sliceSize;

    private String slicePath;

    private String sliceHash;

    private Integer chunkTotal;

    private Integer chunkUploaded;

    private String status;

    private String createBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    private LocalDateTime expireTime;

    public static final String STATUS_UPLOADING = "uploading";
    public static final String STATUS_MERGED = "merged";
    public static final String STATUS_FAILED = "failed";

    // Lombok @Data 手动生成方法
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    
    public String getUploadId() { return uploadId; }
    public void setUploadId(String uploadId) { this.uploadId = uploadId; }
    
    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }
    
    public Long getFileSize() { return fileSize; }
    public void setFileSize(Long fileSize) { this.fileSize = fileSize; }
    
    public String getFileSuffix() { return fileSuffix; }
    public void setFileSuffix(String fileSuffix) { this.fileSuffix = fileSuffix; }
    
    public String getFileType() { return fileType; }
    public void setFileType(String fileType) { this.fileType = fileType; }
    
    public Integer getSliceIndex() { return sliceIndex; }
    public void setSliceIndex(Integer sliceIndex) { this.sliceIndex = sliceIndex; }
    
    public Long getSliceSize() { return sliceSize; }
    public void setSliceSize(Long sliceSize) { this.sliceSize = sliceSize; }
    
    public String getSlicePath() { return slicePath; }
    public void setSlicePath(String slicePath) { this.slicePath = slicePath; }
    
    public String getSliceHash() { return sliceHash; }
    public void setSliceHash(String sliceHash) { this.sliceHash = sliceHash; }
    
    public Integer getChunkTotal() { return chunkTotal; }
    public void setChunkTotal(Integer chunkTotal) { this.chunkTotal = chunkTotal; }
    
    public Integer getChunkUploaded() { return chunkUploaded; }
    public void setChunkUploaded(Integer chunkUploaded) { this.chunkUploaded = chunkUploaded; }
    
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    
    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }
    
    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
    
    public LocalDateTime getExpireTime() { return expireTime; }
    public void setExpireTime(LocalDateTime expireTime) { this.expireTime = expireTime; }
    
    @Override
    public String toString() {
        return "FeFileUploadSlicePO{id=" + id + ", uploadId='" + uploadId + "', fileName='" + fileName + "'}";
    }
    
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof FeFileUploadSlicePO)) return false;
        FeFileUploadSlicePO that = (FeFileUploadSlicePO) o;
        return id != null && id.equals(that.id);
    }
    
    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}