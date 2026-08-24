package org.flowengine.filemanager.application.filemanager.dto.office;

import io.swagger.v3.oas.annotations.media.Schema;

import java.io.Serializable;

/**
 * 20260405-PDF预览信息 DTO
 */
@Schema(description = "PDF预览信息")
public class PdfPreviewDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "任务ID")
    private String taskId;

    @Schema(description = "文件名")
    private String fileName;

    @Schema(description = "PDF文件URL")
    private String pdfUrl;

    @Schema(description = "PDF本地路径")
    private String pdfLocalPath;

    @Schema(description = "总页数")
    private Integer pageCount;

    @Schema(description = "文件大小(字节)")
    private Long fileSize;

    @Schema(description = "转换状态")
    private String status;

    @Schema(description = "缩略图URL")
    private String thumbnailUrl;

    @Schema(description = "过期时间")
    private Long expireTime;

    @Schema(description = "是否支持下载")
    private Boolean canDownload;

    @Schema(description = "是否支持打印")
    private Boolean canPrint;

    // Lombok @Data / @Builder 手动生成
    public String getTaskId() { return taskId; }
    public void setTaskId(String taskId) { this.taskId = taskId; }

    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }

    public String getPdfUrl() { return pdfUrl; }
    public void setPdfUrl(String pdfUrl) { this.pdfUrl = pdfUrl; }

    public String getPdfLocalPath() { return pdfLocalPath; }
    public void setPdfLocalPath(String pdfLocalPath) { this.pdfLocalPath = pdfLocalPath; }

    public Integer getPageCount() { return pageCount; }
    public void setPageCount(Integer pageCount) { this.pageCount = pageCount; }

    public Long getFileSize() { return fileSize; }
    public void setFileSize(Long fileSize) { this.fileSize = fileSize; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getThumbnailUrl() { return thumbnailUrl; }
    public void setThumbnailUrl(String thumbnailUrl) { this.thumbnailUrl = thumbnailUrl; }

    public Long getExpireTime() { return expireTime; }
    public void setExpireTime(Long expireTime) { this.expireTime = expireTime; }

    public Boolean getCanDownload() { return canDownload; }
    public void setCanDownload(Boolean canDownload) { this.canDownload = canDownload; }

    public Boolean getCanPrint() { return canPrint; }
    public void setCanPrint(Boolean canPrint) { this.canPrint = canPrint; }

    // Builder
    public static Builder builder() { return new Builder(); }

    public static class Builder {
        private final PdfPreviewDTO instance = new PdfPreviewDTO();

        public Builder taskId(String taskId) { instance.taskId = taskId; return this; }
        public Builder fileName(String fileName) { instance.fileName = fileName; return this; }
        public Builder pdfUrl(String pdfUrl) { instance.pdfUrl = pdfUrl; return this; }
        public Builder pdfLocalPath(String pdfLocalPath) { instance.pdfLocalPath = pdfLocalPath; return this; }
        public Builder pageCount(Integer pageCount) { instance.pageCount = pageCount; return this; }
        public Builder fileSize(Long fileSize) { instance.fileSize = fileSize; return this; }
        public Builder status(String status) { instance.status = status; return this; }
        public Builder thumbnailUrl(String thumbnailUrl) { instance.thumbnailUrl = thumbnailUrl; return this; }
        public Builder expireTime(Long expireTime) { instance.expireTime = expireTime; return this; }
        public Builder canDownload(Boolean canDownload) { instance.canDownload = canDownload; return this; }
        public Builder canPrint(Boolean canPrint) { instance.canPrint = canPrint; return this; }

        public PdfPreviewDTO build() { return instance; }
    }

    @Override
    public String toString() {
        return "PdfPreviewDTO{fileName='" + fileName + "', status='" + status + "'}";
    }
}
