package org.flowengine.filemanager.infrastructure.filemanager.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 20260328-陈伟华-文件分享 PO
 */
@Data
@TableName("fe_file_manager_share")
public class FeFileManagerSharePO implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private String shareCode;

    private Long fileId;

    private String fileIds;

    private String shareType;

    private String shareRange;

    private String password;

    private LocalDateTime effectiveTime;

    private LocalDateTime expireTime;

    private String btnDown;

    private String btnEdit;

    private String btnSaveas;

    private Integer viewCount;

    @TableLogic
    private String delFlag;

    private String createBy;

    private LocalDateTime createTime;

    private String tenantCode;

    // Lombok @Data 手动生成方法
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    
    public String getShareCode() { return shareCode; }
    public void setShareCode(String shareCode) { this.shareCode = shareCode; }
    
    public Long getFileId() { return fileId; }
    public void setFileId(Long fileId) { this.fileId = fileId; }
    
    public String getFileIds() { return fileIds; }
    public void setFileIds(String fileIds) { this.fileIds = fileIds; }
    
    public String getShareType() { return shareType; }
    public void setShareType(String shareType) { this.shareType = shareType; }
    
    public String getShareRange() { return shareRange; }
    public void setShareRange(String shareRange) { this.shareRange = shareRange; }
    
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
    
    public LocalDateTime getEffectiveTime() { return effectiveTime; }
    public void setEffectiveTime(LocalDateTime effectiveTime) { this.effectiveTime = effectiveTime; }
    
    public LocalDateTime getExpireTime() { return expireTime; }
    public void setExpireTime(LocalDateTime expireTime) { this.expireTime = expireTime; }
    
    public String getBtnDown() { return btnDown; }
    public void setBtnDown(String btnDown) { this.btnDown = btnDown; }
    
    public String getBtnEdit() { return btnEdit; }
    public void setBtnEdit(String btnEdit) { this.btnEdit = btnEdit; }
    
    public String getBtnSaveas() { return btnSaveas; }
    public void setBtnSaveas(String btnSaveas) { this.btnSaveas = btnSaveas; }
    
    public Integer getViewCount() { return viewCount; }
    public void setViewCount(Integer viewCount) { this.viewCount = viewCount; }
    
    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
    
    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }
    
    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
    
    public String getTenantCode() { return tenantCode; }
    public void setTenantCode(String tenantCode) { this.tenantCode = tenantCode; }
    
    @Override
    public String toString() {
        return "FeFileManagerSharePO{id=" + id + ", shareCode='" + shareCode + "', fileId=" + fileId + "}";
    }
    
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof FeFileManagerSharePO)) return false;
        FeFileManagerSharePO that = (FeFileManagerSharePO) o;
        return id != null && id.equals(that.id);
    }
    
    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}