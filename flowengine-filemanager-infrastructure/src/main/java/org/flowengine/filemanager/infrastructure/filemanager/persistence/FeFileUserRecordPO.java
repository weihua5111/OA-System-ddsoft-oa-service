package org.flowengine.filemanager.infrastructure.filemanager.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 20260330-文件管理-用户文件记录 PO
 * 支持：最近访问(type=1)、常用(type=2)、收藏(type=3)
 */
@Data
@TableName("fe_file_user_record")
public class FeFileUserRecordPO implements Serializable {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private String userId;

    private Long fileId;

    private String fileName;

    private String fileType;

    private Integer type;

    /**
     * 20261026-chenweihua：本人对该文件的累计操作次数（访问/编辑/分享/下载）。
     *
     * <p>最近使用不再用「时间」收录，而是用「次数」——
     * 只有反复在用的文件才值得出现在最近使用里，一次误点不算。</p>
     */
    private Integer accessCount;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    public static final int TYPE_RECENT = 1;
    public static final int TYPE_COMMON = 2;
    public static final int TYPE_FAVORITE = 3;

    // Lombok @Data 手动生成方法
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    
    public Long getFileId() { return fileId; }
    public void setFileId(Long fileId) { this.fileId = fileId; }
    
    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }
    
    public String getFileType() { return fileType; }
    public void setFileType(String fileType) { this.fileType = fileType; }
    
    public Integer getType() { return type; }
    public void setType(Integer type) { this.type = type; }

    public Integer getAccessCount() { return accessCount; }
    public void setAccessCount(Integer accessCount) { this.accessCount = accessCount; }
    
    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
    
    public LocalDateTime getUpdateTime() { return updateTime; }
    public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }
    
    @Override
    public String toString() {
        return "FeFileUserRecordPO{id=" + id + ", userId='" + userId + "', fileId=" + fileId + ", type=" + type + "}";
    }
    
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof FeFileUserRecordPO)) return false;
        FeFileUserRecordPO that = (FeFileUserRecordPO) o;
        return id != null && id.equals(that.id);
    }
    
    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}