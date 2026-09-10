package org.flowengine.filemanager.infrastructure.filemanager.persistence.office;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 20260405-PDF转换记录实体
 * 用于方案三：PDF转换后端预览服务
 */
@Data
@TableName("fe_office_pdf_conversion")
public class FeOfficePdfConversionPO implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private String taskId;

    private Long sourceFileId;

    private String sourceFileName;

    private String sourceFileUrl;

    /** 对应表字段 target_file_url */
    @TableField("target_file_url")
    private String targetPdfUrl;

    private String conversionStatus;

    private Integer pageCount;

    private Long fileSize;

    private String errorMsg;

    private Long userId;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    private LocalDateTime expireTime;

    // Lombok @Data 手动生成方法
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    
    public String getTaskId() { return taskId; }
    public void setTaskId(String taskId) { this.taskId = taskId; }
    
    public Long getSourceFileId() { return sourceFileId; }
    public void setSourceFileId(Long sourceFileId) { this.sourceFileId = sourceFileId; }
    
    public String getSourceFileName() { return sourceFileName; }
    public void setSourceFileName(String sourceFileName) { this.sourceFileName = sourceFileName; }
    
    public String getSourceFileUrl() { return sourceFileUrl; }
    public void setSourceFileUrl(String sourceFileUrl) { this.sourceFileUrl = sourceFileUrl; }
    
    public String getTargetPdfUrl() { return targetPdfUrl; }
    public void setTargetPdfUrl(String targetPdfUrl) { this.targetPdfUrl = targetPdfUrl; }
    
    public String getConversionStatus() { return conversionStatus; }
    public void setConversionStatus(String conversionStatus) { this.conversionStatus = conversionStatus; }
    
    public Integer getPageCount() { return pageCount; }
    public void setPageCount(Integer pageCount) { this.pageCount = pageCount; }
    
    public Long getFileSize() { return fileSize; }
    public void setFileSize(Long fileSize) { this.fileSize = fileSize; }
    
    public String getErrorMsg() { return errorMsg; }
    public void setErrorMsg(String errorMsg) { this.errorMsg = errorMsg; }
    
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    
    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
    
    public LocalDateTime getUpdateTime() { return updateTime; }
    public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }
    
    public LocalDateTime getExpireTime() { return expireTime; }
    public void setExpireTime(LocalDateTime expireTime) { this.expireTime = expireTime; }
    
    @Override
    public String toString() {
        return "FeOfficePdfConversionPO{id=" + id + ", sourceFileId=" + sourceFileId + ", conversionStatus='" + conversionStatus + "'}";
    }
    
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof FeOfficePdfConversionPO)) return false;
        FeOfficePdfConversionPO that = (FeOfficePdfConversionPO) o;
        return id != null && id.equals(that.id);
    }
    
    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}