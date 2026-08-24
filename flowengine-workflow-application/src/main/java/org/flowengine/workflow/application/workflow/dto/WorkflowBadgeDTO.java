package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;

/**
 * 角标数据传输对象
 */
@Data
@Schema(name = "WorkflowBadgeDTO", description = "角标数据传输对象")
public class WorkflowBadgeDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "流程定义ID")
    private String procId;

    @Schema(description = "待办数量")
    private Integer todoCount;

    @Schema(description = "已办数量")
    private Integer doneCount;

    @Schema(description = "抄送数量")
    private Integer ccCount;

    @Schema(description = "总数量")
    private Integer totalCount;
}
