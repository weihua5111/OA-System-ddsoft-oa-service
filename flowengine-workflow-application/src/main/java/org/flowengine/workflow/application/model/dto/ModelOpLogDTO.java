package org.flowengine.workflow.application.model.dto;

import com.alibaba.excel.annotation.ExcelProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 流程模型操作日志响应
 */
@Data
@Schema(description = "流程模型操作日志")
public class ModelOpLogDTO {

    @ExcelProperty("日志ID")
    @Schema(description = "日志ID")
    private Long id;

    @ExcelProperty("模型ID")
    @Schema(description = "模型ID")
    private Long modelId;

    @ExcelProperty("模型Key")
    @Schema(description = "模型Key")
    private String modelKey;

    @ExcelProperty("模型名称")
    @Schema(description = "模型名称")
    private String modelName;

    @Schema(description = "操作类型: delete/restore/purge/deploy/undeploy")
    private String operation;

    @ExcelProperty("操作类型")
    @Schema(description = "操作类型标签")
    private String operationLabel;

    @Schema(description = "操作人ID")
    private Long operatorId;

    @ExcelProperty("操作人")
    @Schema(description = "操作人姓名")
    private String operatorName;

    @ExcelProperty("操作IP")
    @Schema(description = "操作人IP")
    private String operateIp;

    @ExcelProperty("操作时间")
    @Schema(description = "操作时间")
    private LocalDateTime operateTime;

    @ExcelProperty("备注")
    @Schema(description = "备注")
    private String remark;
}
