package org.flowengine.admin.application.home.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 我申请的流程DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "我申请的流程DTO")
public class MyApplyDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "流程实例ID")
    private String instanceId;

    @Schema(description = "流程名称")
    private String processName;

    @Schema(description = "发起时间")
    private String startTime;

    @Schema(description = "当前步骤")
    private String currentStep;

    @Schema(description = "状态: running-进行中, completed-已完成, cancelled-已取消")
    private String status;

    @Schema(description = "当前处理人")
    private String currentAssignee;

    @Schema(description = "表单ID")
    private String formId;

    @Schema(description = "流程定义Key")
    private String processDefinitionKey;

    @Schema(description = "结束时间")
    private String endTime;

    @Schema(description = "摘要信息JSON")
    private String abstractInfo;

    @Schema(description = "耗时")
    private String consumeTime;
}
