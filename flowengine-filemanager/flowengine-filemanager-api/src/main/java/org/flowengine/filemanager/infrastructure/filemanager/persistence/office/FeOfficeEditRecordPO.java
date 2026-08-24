package org.flowengine.filemanager.infrastructure.filemanager.persistence.office;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 20260405-Office 编辑记录 PO
 * 记录文件在线编辑的历史信息
 */
@Data
@TableName("fe_office_edit_record")
public class FeOfficeEditRecordPO implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long fileId;

    private String fileName;

    private String fileExtension;

    private String documentKey;

    private String editMode;

    private String editorType;

    private LocalDateTime editStartTime;

    private LocalDateTime editEndTime;

    private Integer editDuration;

    private Long userId;

    private String userName;

    private String userIp;

    private String editStatus;

    private Integer saveStatus;

    private Integer newVersionNum;

    private Integer callbackStatus;

    private String errorMsg;

    private String remark;

    private String tenantCode;

    @TableLogic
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
    
    public String getFileExtension() { return fileExtension; }
    public void setFileExtension(String fileExtension) { this.fileExtension = fileExtension; }
    
    public String getDocumentKey() { return documentKey; }
    public void setDocumentKey(String documentKey) { this.documentKey = documentKey; }
    
    public String getEditMode() { return editMode; }
    public void setEditMode(String editMode) { this.editMode = editMode; }
    
    public String getEditorType() { return editorType; }
    public void setEditorType(String editorType) { this.editorType = editorType; }
    
    public LocalDateTime getEditStartTime() { return editStartTime; }
    public void setEditStartTime(LocalDateTime editStartTime) { this.editStartTime = editStartTime; }
    
    public LocalDateTime getEditEndTime() { return editEndTime; }
    public void setEditEndTime(LocalDateTime editEndTime) { this.editEndTime = editEndTime; }
    
    public Integer getEditDuration() { return editDuration; }
    public void setEditDuration(Integer editDuration) { this.editDuration = editDuration; }
    
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    
    public String getUserName() { return userName; }
    public void setUserName(String userName) { this.userName = userName; }
    
    public String getUserIp() { return userIp; }
    public void setUserIp(String userIp) { this.userIp = userIp; }
    
    public String getEditStatus() { return editStatus; }
    public void setEditStatus(String editStatus) { this.editStatus = editStatus; }
    
    public Integer getSaveStatus() { return saveStatus; }
    public void setSaveStatus(Integer saveStatus) { this.saveStatus = saveStatus; }
    
    public Integer getNewVersionNum() { return newVersionNum; }
    public void setNewVersionNum(Integer newVersionNum) { this.newVersionNum = newVersionNum; }
    
    public Integer getCallbackStatus() { return callbackStatus; }
    public void setCallbackStatus(Integer callbackStatus) { this.callbackStatus = callbackStatus; }
    
    public String getErrorMsg() { return errorMsg; }
    public void setErrorMsg(String errorMsg) { this.errorMsg = errorMsg; }
    
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    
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
        return "FeOfficeEditRecordPO{id=" + id + ", fileId=" + fileId + ", fileName='" + fileName + "', editStatus='" + editStatus + "'}";
    }
    
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof FeOfficeEditRecordPO)) return false;
        FeOfficeEditRecordPO that = (FeOfficeEditRecordPO) o;
        return id != null && id.equals(that.id);
    }
    
    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}