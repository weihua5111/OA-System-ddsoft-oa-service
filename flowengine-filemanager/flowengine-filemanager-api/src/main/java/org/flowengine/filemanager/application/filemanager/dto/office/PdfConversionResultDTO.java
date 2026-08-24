package org.flowengine.filemanager.application.filemanager.dto.office;

import io.swagger.v3.oas.annotations.media.Schema;

import java.io.Serializable;

/**
 * 20260405-PDF转换结果 DTO
 */
@Schema(description = "PDF转换结果")
public class PdfConversionResultDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "任务ID")
    private String taskId;

    @Schema(description = "转换状态")
    private String status;

    @Schema(description = "源文件名")
    private String sourceFileName;

    @Schema(description = "源文件URL")
    private String sourceFileUrl;

    @Schema(description = "PDF文件URL")
    private String pdfFileUrl;

    @Schema(description = "PDF本地路径")
    private String pdfLocalPath;

    @Schema(description = "PDF页数")
    private Integer pageCount;

    @Schema(description = "文件大小(字节)")
    private Long fileSize;

    @Schema(description = "缩略图URL")
    private String thumbnailUrl;

    @Schema(description = "转换进度")
    private Integer progress;

    @Schema(description = "错误信息")
    private String errorMsg;

    @Schema(description = "过期时间戳")
    private Long expireTime;

    @Schema(description = "创建时间戳")
    private Long createTime;

    // Lombok @Data / @Builder 手动生成
    public String getTaskId() { return taskId; }
    public void setTaskId(String taskId) { this.taskId = taskId; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getSourceFileName() { return sourceFileName; }
    public void setSourceFileName(String sourceFileName) { this.sourceFileName = sourceFileName; }

    public String getSourceFileUrl() { return sourceFileUrl; }
    public void setSourceFileUrl(String sourceFileUrl) { this.sourceFileUrl = sourceFileUrl; }

    public String getPdfFileUrl() { return pdfFileUrl; }
    public void setPdfFileUrl(String pdfFileUrl) { this.pdfFileUrl = pdfFileUrl; }

    public String getPdfLocalPath() { return pdfLocalPath; }
    public void setPdfLocalPath(String pdfLocalPath) { this.pdfLocalPath = pdfLocalPath; }

    public Integer getPageCount() { return pageCount; }
    public void setPageCount(Integer pageCount) { this.pageCount = pageCount; }

    public Long getFileSize() { return fileSize; }
    public void setFileSize(Long fileSize) { this.fileSize = fileSize; }

    public String getThumbnailUrl() { return thumbnailUrl; }
    public void setThumbnailUrl(String thumbnailUrl) { this.thumbnailUrl = thumbnailUrl; }

    public Integer getProgress() { return progress; }
    public void setProgress(Integer progress) { this.progress = progress; }

    public String getErrorMsg() { return errorMsg; }
    public void setErrorMsg(String errorMsg) { this.errorMsg = errorMsg; }

    public Long getExpireTime() { return expireTime; }
    public void setExpireTime(Long expireTime) { this.expireTime = expireTime; }

    public Long getCreateTime() { return createTime; }
    public void setCreateTime(Long createTime) { this.createTime = createTime; }

    // Builder
    public static Builder builder() { return new Builder(); }

    public static class Builder {
        private final PdfConversionResultDTO instance = new PdfConversionResultDTO();

        public Builder taskId(String taskId) { instance.taskId = taskId; return this; }
        public Builder status(String status) { instance.status = status; return this; }
        public Builder sourceFileName(String sourceFileName) { instance.sourceFileName = sourceFileName; return this; }
        public Builder sourceFileUrl(String sourceFileUrl) { instance.sourceFileUrl = sourceFileUrl; return this; }
        public Builder pdfFileUrl(String pdfFileUrl) { instance.pdfFileUrl = pdfFileUrl; return this; }
        public Builder pdfLocalPath(String pdfLocalPath) { instance.pdfLocalPath = pdfLocalPath; return this; }
        public Builder pageCount(Integer pageCount) { instance.pageCount = pageCount; return this; }
        public Builder fileSize(Long fileSize) { instance.fileSize = fileSize; return this; }
        public Builder thumbnailUrl(String thumbnailUrl) { instance.thumbnailUrl = thumbnailUrl; return this; }
        public Builder progress(Integer progress) { instance.progress = progress; return this; }
        public Builder errorMsg(String errorMsg) { instance.errorMsg = errorMsg; return this; }
        public Builder expireTime(Long expireTime) { instance.expireTime = expireTime; return this; }
        public Builder createTime(Long createTime) { instance.createTime = createTime; return this; }

        public PdfConversionResultDTO build() { return instance; }
    }

    @Override
    public String toString() {
        return "PdfConversionResultDTO{taskId='" + taskId + "', status='" + status + "'}";
    }
}
