package org.flowengine.filemanager.infrastructure.filemanager.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 20260330-文件管理-文件预览缓存 PO
 */
@Data
@TableName("fe_file_preview_cache")
public class FeFilePreviewCachePO implements Serializable {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long fileId;

    private String sourceSuffix;

    private String cachePath;

    private Long cacheSize;

    private String pageRange;

    private String sourceHash;

    private Integer hitCount;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    private LocalDateTime lastHitTime;

    private LocalDateTime expireTime;

    // Lombok @Data 手动生成方法
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    
    public Long getFileId() { return fileId; }
    public void setFileId(Long fileId) { this.fileId = fileId; }
    
    public String getSourceSuffix() { return sourceSuffix; }
    public void setSourceSuffix(String sourceSuffix) { this.sourceSuffix = sourceSuffix; }
    
    public String getCachePath() { return cachePath; }
    public void setCachePath(String cachePath) { this.cachePath = cachePath; }
    
    public Long getCacheSize() { return cacheSize; }
    public void setCacheSize(Long cacheSize) { this.cacheSize = cacheSize; }
    
    public String getPageRange() { return pageRange; }
    public void setPageRange(String pageRange) { this.pageRange = pageRange; }
    
    public String getSourceHash() { return sourceHash; }
    public void setSourceHash(String sourceHash) { this.sourceHash = sourceHash; }
    
    public Integer getHitCount() { return hitCount; }
    public void setHitCount(Integer hitCount) { this.hitCount = hitCount; }
    
    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
    
    public LocalDateTime getLastHitTime() { return lastHitTime; }
    public void setLastHitTime(LocalDateTime lastHitTime) { this.lastHitTime = lastHitTime; }
    
    public LocalDateTime getExpireTime() { return expireTime; }
    public void setExpireTime(LocalDateTime expireTime) { this.expireTime = expireTime; }
    
    @Override
    public String toString() {
        return "FeFilePreviewCachePO{id=" + id + ", fileId=" + fileId + ", sourceSuffix='" + sourceSuffix + "'}";
    }
    
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof FeFilePreviewCachePO)) return false;
        FeFilePreviewCachePO that = (FeFilePreviewCachePO) o;
        return id != null && id.equals(that.id);
    }
    
    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}