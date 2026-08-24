package org.flowengine.application.report.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 报表导出请求DTO
 *
 * @author 陈伟华 Team
 * @since 2026-04-17
 */
@Data
@Schema(description = "报表导出请求DTO")
public class ReportExportRequestDTO {

    @NotNull(message = "报表ID不能为空")
    @Schema(description = "报表ID")
    private Long reportId;

    @NotBlank(message = "导出格式不能为空")
    @Schema(description = "导出格式：PDF EXCEL WORD HTML")
    private String exportFormat;

    @Schema(description = "导出参数（JSON格式）")
    private String exportParams;

    @Schema(description = "文件名称（不含扩展名）")
    private String fileName;

    @Schema(description = "页面标题")
    private String pageTitle;

    @Schema(description = "是否分页")
    private Boolean pagination;

    @Schema(description = "纸张大小（PDF导出用）")
    private String pageSize;

    @Schema(description = "页面方向：portrait-纵向 landscape-横向")
    private String orientation;
}