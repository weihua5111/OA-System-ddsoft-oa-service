package org.flowengine.indicator.domain.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 20261115-chenweihua
 * 待办配置（表 ind_todo_config）。count 的取数口径分两种：
 * ticket_type 非空 ⇒ 读时按该类型未完成工单数现算；否则取 base_count。
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "待办配置")
public class IndTodoConfig {

    private String type;

    /** 基础计数（工单类待办不使用） */
    private Integer baseCount;

    private String route;

    /** 关联工单类型；非空时 count 按未完成工单现算 */
    private String ticketType;
}
