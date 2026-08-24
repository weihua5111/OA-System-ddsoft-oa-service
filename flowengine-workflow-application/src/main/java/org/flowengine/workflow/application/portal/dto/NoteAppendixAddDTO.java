package org.flowengine.workflow.application.portal.dto;

import jakarta.validation.constraints.NotNull;

/**
 * 添加笔记附件请求DTO
 */
public class NoteAppendixAddDTO {

    @NotNull(message = "文件ID不能为空")
    private Long fileId;

    private String fileName;
    private Long fileSize;
    private String fileType;
    private String fileUrl;
    private String fileExt;
    private Integer sortOrder;
    private String remark;

    public NoteAppendixAddDTO() {
        this.sortOrder = 0;
        this.fileExt = "";
    }

    public NoteAppendixAddDTO(Long fileId, String fileName, Long fileSize, String fileType,
                              String fileUrl, String fileExt, Integer sortOrder, String remark) {
        this.fileId = fileId;
        this.fileName = fileName;
        this.fileSize = fileSize;
        this.fileType = fileType;
        this.fileUrl = fileUrl;
        this.fileExt = fileExt != null ? fileExt : "";
        this.sortOrder = sortOrder != null ? sortOrder : 0;
        this.remark = remark;
    }

    public Long getFileId() { return fileId; }
    public void setFileId(Long fileId) { this.fileId = fileId; }
    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }
    public Long getFileSize() { return fileSize; }
    public void setFileSize(Long fileSize) { this.fileSize = fileSize; }
    public String getFileType() { return fileType; }
    public void setFileType(String fileType) { this.fileType = fileType; }
    public String getFileUrl() { return fileUrl; }
    public void setFileUrl(String fileUrl) { this.fileUrl = fileUrl; }
    public String getFileExt() { return fileExt; }
    public void setFileExt(String fileExt) { this.fileExt = fileExt; }
    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
