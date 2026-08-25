package org.flowengine.filemanager.application.filemanager.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/**
 * 20260408-PDF封面生成请求 DTO
 *
 * @author weihua
 */
@Schema(description = "PDF封面生成请求")
@Data
public class FePdfCoverDTO {

    @NotNull(message = "文件ID不能为空")
    @Schema(description = "文件ID(单个生成时使用)", requiredMode = Schema.RequiredMode.REQUIRED)
    private Long fileId;

    @Schema(description = "文件ID列表(批量生成时使用)")
    private List<Long> fileIds;

    @Schema(description = "封面宽度(像素)")
    private Integer coverWidth;

    @Schema(description = "封面高度(像素)")
    private Integer coverHeight;

    @Schema(description = "封面格式: jpg, png")
    private String coverFormat;

    @Schema(description = "封面质量(0.1-1.0)")
    private Float quality;

    @Schema(description = "DPI分辨率")
    private Integer dpi;

    public FePdfCoverDTO() {
        this.coverWidth = 190;
        this.coverHeight = 229;
        this.coverFormat = "jpg";
        this.quality = 0.85f;
        this.dpi = 72;
    }
}
