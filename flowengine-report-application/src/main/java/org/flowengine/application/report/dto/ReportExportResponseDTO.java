package org.flowengine.application.report.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 报表导出响应DTO
 *
 * @author 陈伟华 Team
 * @since 2026-04-17
 */
@Data
@Schema(description = "报表导出响应DTO")
public class ReportExportResponseDTO {

    @Schema(description = "导出记录ID")
    private Long exportId;

    @Schema(description = "报表ID")
    private Long reportId;

    @Schema(description = "报表名称")
    private String reportName;

    @Schema(description = "导出格式")
    private String exportFormat;

    @Schema(description = "导出文件名称")
    private String fileName;

    @Schema(description = "导出文件大小")
    private String fileSize;

    @Schema(description = "导出状态")
    private String exportStatus;

    @Schema(description = "导出状态描述")
    private String statusDesc;

    @Schema(description = "下载URL")
    private String downloadUrl;

    @Schema(description = "导出耗时（毫秒）")
    private Long duration;

    @Schema(description = "创建时间")
    private String createTime;
}