package org.flowengine.workflow.domain.model.condition;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;
import java.util.Map;

/**
 * 单个条件配置值对象
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Schema(description = "单个条件配置")
public record SingleCondition(
        @Schema(description = "条件类型")
        String conditionType,

        @Schema(description = "字段ID(field条件用)")
        String fieldId,

        @Schema(description = "运算符")
        String operator,

        @Schema(description = "目标值")
        Object value,

        @Schema(description = "最小值(BETWEEN用)")
        Object minValue,

        @Schema(description = "最大值(BETWEEN用)")
        Object maxValue,

        @Schema(description = "值列表(IN/NOT_IN用)")
        List<Object> values,

        @Schema(description = "步骤ID(stepApprover条件用)")
        String stepId,

        @Schema(description = "用户ID(stepApprover条件用)")
        String userId,

        @Schema(description = "属性名(userAttr条件用)")
        String attrName
) {}
