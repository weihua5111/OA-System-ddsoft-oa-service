package org.flowengine.workflow.domain.model.condition;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;
import java.util.Map;

/**
 * 条件配置值对象
 * 代表条件用户解析中的条件配置结构
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Schema(description = "条件配置")
public record ConditionConfig(
        @Schema(description = "条件类型: field|stepApprover|userAttr")
        String conditionType,

        @Schema(description = "连接符: AND|OR")
        String logic,

        @Schema(description = "条件列表")
        List<SingleCondition> conditions
) {}
