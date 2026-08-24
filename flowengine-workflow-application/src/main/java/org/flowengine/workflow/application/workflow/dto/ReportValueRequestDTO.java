package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 报表控件计算值请求DTO
 * 兼容oa-jees…系统: com.jeespring.modules.workFlowInst.entity.ReportValueVo
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "报表控件计算值请求")
public class ReportValueRequestDTO {
    @Schema(description = "计算公式，如: ${field1} + ${field2}")
    private String dataMethod;

    @Schema(description = "SQL数据配置列表")
    private List<SqlDataItem> sqlData;

    @Schema(description = "流程实例ID")
    private String flowInstId;

    /**
     * SQL数据项
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "SQL数据项")
    public static class SqlDataItem {
        @Schema(description = "索引")
        private String index;

        @Schema(description = "流程ID")
        private String flowId;

        @Schema(description = "流程步骤ID")
        private String flowStepId;

        @Schema(description = "表单ID")
        private String stepFormId;

        @Schema(description = "表单字段")
        private String formField;

        @Schema(description = "数据范围")
        private String dataRange;

        @Schema(description = "数据范围值")
        private Object dataRangeValue;

        @Schema(description = "值类型: SUM, COUNT, AVG, MAX, MIN, NEW")
        private String valueType;

        @Schema(description = "值时间范围")
        private String valueTimeRange;
    }
}
