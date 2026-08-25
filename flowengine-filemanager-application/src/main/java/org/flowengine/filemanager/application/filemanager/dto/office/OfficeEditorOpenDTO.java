package org.flowengine.filemanager.application.filemanager.dto.office;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 20260405-打开 Office 编辑器请求 DTO
 */
@Data
public class OfficeEditorOpenDTO {

    @NotBlank(message = "文件ID不能为空")
    private String fileId;

    private String fileName;

    private String mode = "edit";

    private String type = "desktop";

    private String fileExtension;

    private Integer tempFile = 0;

    private Integer versionNum;

    private String fileNum;

    private String fileUrl;

    private String downUrl;

    private String callbackMethod = "org.flowengine.filemanager.web.office.OfficeEditorCallbackController.onFileSaved";

    // Lombok @Data 手动生成的 getter/setter
    public String getFileId() { return fileId; }
    public void setFileId(String fileId) { this.fileId = fileId; }
    
    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }
    
    public String getMode() { return mode; }
    public void setMode(String mode) { this.mode = mode; }
    
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    
    public String getFileExtension() { return fileExtension; }
    public void setFileExtension(String fileExtension) { this.fileExtension = fileExtension; }
    
    public Integer getTempFile() { return tempFile; }
    public void setTempFile(Integer tempFile) { this.tempFile = tempFile; }
    
    public Integer getVersionNum() { return versionNum; }
    public void setVersionNum(Integer versionNum) { this.versionNum = versionNum; }
    
    public String getFileNum() { return fileNum; }
    public void setFileNum(String fileNum) { this.fileNum = fileNum; }
    
    public String getFileUrl() { return fileUrl; }
    public void setFileUrl(String fileUrl) { this.fileUrl = fileUrl; }
    
    public String getDownUrl() { return downUrl; }
    public void setDownUrl(String downUrl) { this.downUrl = downUrl; }
    
    public String getCallbackMethod() { return callbackMethod; }
    public void setCallbackMethod(String callbackMethod) { this.callbackMethod = callbackMethod; }
    
    @Override
    public String toString() {
        return "OfficeEditorOpenDTO{fileId='" + fileId + "', fileName='" + fileName + "', mode='" + mode + "'}";
    }
    
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof OfficeEditorOpenDTO)) return false;
        OfficeEditorOpenDTO that = (OfficeEditorOpenDTO) o;
        return fileId != null ? fileId.equals(that.fileId) : that.fileId == null;
    }
    
    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}