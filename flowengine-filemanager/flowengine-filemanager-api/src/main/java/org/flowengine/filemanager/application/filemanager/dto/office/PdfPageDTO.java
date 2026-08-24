package org.flowengine.filemanager.application.filemanager.dto.office;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.io.Serializable;

/**
 * 20260405-PDF页面信息 DTO
 */
@Data
@Builder
@Schema(description = "PDF页面信息")
public class PdfPageDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 任务ID
     */
    @Schema(description = "任务ID")
    private String taskId;

    /**
     * 页码(从1开始)
     */
    @Schema(description = "页码")
    private Integer pageNum;

    /**
     * 图片URL
     */
    @Schema(description = "图片URL")
    private String imageUrl;

    /**
     * 图片本地路径
     */
    @Schema(description = "图片本地路径")
    private String imageLocalPath;

    /**
     * 页面宽度
     */
    @Schema(description = "页面宽度")
    private Integer width;

    /**
     * 页面高度
     */
    @Schema(description = "页面高度")
    private Integer height;

    /**
     * 是否为最后一页
     */
    @Schema(description = "是否最后一页")
    private Boolean isLastPage;
}
