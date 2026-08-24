package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 我的相关流程实例VO
 * 用于返回与当前用户相关的流程实例列表（包括发起、办理、抄送的）
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "我的相关流程实例")
public class MyRelatedInstanceVO {
    @Schema(description = "实例ID")
    private String instId;

    @Schema(description = "流程名称")
    private String name;

    @Schema(description = "流水号")
    private String sn;

    @Schema(description = "发起人")
    private String starter;

    @Schema(description = "发起人名称")
    private String starterName;

    @Schema(description = "流程定义ID")
    private String procId;

    @Schema(description = "流程定义名称")
    private String procName;

    @Schema(description = "当前步骤名称")
    private String currentStepName;

    @Schema(description = "状态: 1-申请, 2-执行中, 3-已办理, 9-已终结")
    private Integer status;

    @Schema(description = "发起时间")
    private String startTime;

    @Schema(description = "结束时间")
    private String endTime;

    @Schema(description = "紧急程度")
    private String urgency;

    @Schema(description = "关联类型: launch-发起, handle-办理, cc-抄送")
    private String relateType;

    @Schema(description = "关联时间")
    private String relateTime;
}
