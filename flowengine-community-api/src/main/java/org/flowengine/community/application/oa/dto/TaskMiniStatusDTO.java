package org.flowengine.community.application.oa.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 轻量任务状态 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "轻量任务状态DTO")
public class TaskMiniStatusDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "主键ID")
    private Long id;

    @Schema(description = "用户ID")
    private String userId;

    @Schema(description = "任务ID")
    private Long taskId;

    @Schema(description = "状态: 0-待处理, 1-进行中, 2-已完成")
    private Integer status;

    @Schema(description = "备注")
    private String remark;
}