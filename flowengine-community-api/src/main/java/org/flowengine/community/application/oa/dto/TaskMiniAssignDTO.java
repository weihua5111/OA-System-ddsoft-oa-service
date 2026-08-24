package org.flowengine.community.application.oa.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 任务分配 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "任务分配DTO")
public class TaskMiniAssignDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "主键ID")
    private Long id;

    @Schema(description = "任务ID")
    private Long taskId;

    @Schema(description = "订单ID")
    private String orderId;

    @Schema(description = "执行人ID列表")
    private List<String> userIds;

    @Schema(description = "执行人ID")
    private String executorId;

    @Schema(description = "执行人名称")
    private String executorName;

    @Schema(description = "类型")
    private String type;

    @Schema(description = "备注")
    private String memo;

    @Schema(description = "截止日期")
    private java.time.LocalDateTime deadline;
}
