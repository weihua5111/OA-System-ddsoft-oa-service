package org.flowengine.indicator.domain.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.flowengine.indicator.domain.support.IndNumberSerializer;
import tools.jackson.databind.annotation.JsonSerialize;

/**
 * 20261115-chenweihua
 * 待办项（契约 TodoItem）。count 是<b>读时现算</b>：
 * 配置表存 base_count，工单类待办按 ticket_type 统计未完成工单数。
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "待办项")
public class IndTodoItem {

    private String type;

    @JsonSerialize(using = IndNumberSerializer.class)
    private Integer count;

    private String route;
}
