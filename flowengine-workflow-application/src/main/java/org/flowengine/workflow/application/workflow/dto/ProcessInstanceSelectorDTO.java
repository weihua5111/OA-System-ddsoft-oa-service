package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 流程实例选择器数据查询DTO
 * 用于获取实例选择器数据（下拉选择流程实例）
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "流程实例选择器查询参数")
public class ProcessInstanceSelectorDTO {
    @Schema(description = "流程定义ID")
    private String procId;

    @Schema(description = "流程实例ID")
    private String instId;

    @Schema(description = "发起人用户ID")
    private String starter;

    @Schema(description = "状态: 1-进行中, 3-已完成")
    private Integer status;

    @Schema(description = "关键字搜索（名称/流水号）")
    private String keyword;

    @Schema(description = "页码", defaultValue = "1")
    private Integer pageNum;

    @Schema(description = "每页数量", defaultValue = "20")
    private Integer pageSize;
}