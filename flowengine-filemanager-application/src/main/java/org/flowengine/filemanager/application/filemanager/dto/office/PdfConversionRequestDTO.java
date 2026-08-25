package org.flowengine.filemanager.application.filemanager.dto.office;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

import java.io.Serializable;

/**
 * 20260405-PDF转换请求 DTO
 */
@Schema(description = "PDF转换请求")
public class PdfConversionRequestDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "源文件ID")
    private Long sourceFileId;

    @NotBlank(message = "文件URL不能为空")
    @Schema(description = "源文件URL", required = true)
    private String fileUrl;

    @Schema(description = "源文件名")
    private String fileName;

    @Schema(description = "文件扩展名")
    private String fileExtension;

    @Schema(description = "是否转换为图片列表")
    private Boolean convertToImages = false;

    @Schema(description = "是否生成缩略图")
    private Boolean generateThumbnail = true;

    @Schema(description = "是否启用水印")
    private Boolean watermarkEnabled;

    @Schema(description = "水印文本")
    private String watermarkText;

    @Schema(description = "用户ID")
    private Long userId;

    // Lombok @Data 手动生成
    public Long getSourceFileId() { return sourceFileId; }
    public void setSourceFileId(Long sourceFileId) { this.sourceFileId = sourceFileId; }

    public String getFileUrl() { return fileUrl; }
    public void setFileUrl(String fileUrl) { this.fileUrl = fileUrl; }

    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }

    public String getFileExtension() { return fileExtension; }
    public void setFileExtension(String fileExtension) { this.fileExtension = fileExtension; }

    public Boolean getConvertToImages() { return convertToImages; }
    public void setConvertToImages(Boolean convertToImages) { this.convertToImages = convertToImages; }

    public Boolean getGenerateThumbnail() { return generateThumbnail; }
    public void setGenerateThumbnail(Boolean generateThumbnail) { this.generateThumbnail = generateThumbnail; }

    public Boolean getWatermarkEnabled() { return watermarkEnabled; }
    public void setWatermarkEnabled(Boolean watermarkEnabled) { this.watermarkEnabled = watermarkEnabled; }

    public String getWatermarkText() { return watermarkText; }
    public void setWatermarkText(String watermarkText) { this.watermarkText = watermarkText; }

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }

    @Override
    public String toString() {
        return "PdfConversionRequestDTO{fileUrl='" + fileUrl + "'}";
    }
}
