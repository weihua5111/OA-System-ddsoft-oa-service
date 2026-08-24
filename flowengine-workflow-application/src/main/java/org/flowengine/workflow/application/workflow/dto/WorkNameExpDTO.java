package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 工作名称表达式参数 DTO - 兼容oa-jees…系统接口
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "工作名称表达式")
public class WorkNameExpDTO {
    @Schema(description = "流程ID")
    private String processId;

    @Schema(description = "自动编号起始值")
    private Integer autoBeginNumber;

    @Schema(description = "自动编号长度")
    private Integer autoNumberLength;

    @Schema(description = "工作名称表达式")
    private String workNameExpression;
}
