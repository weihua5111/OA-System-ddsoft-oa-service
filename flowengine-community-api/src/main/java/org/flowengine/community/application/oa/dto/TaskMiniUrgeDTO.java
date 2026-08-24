package org.flowengine.community.application.oa.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 任务催办 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "任务催办DTO")
public class TaskMiniUrgeDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "主键ID")
    private Long id;

    @Schema(description = "用户ID列表")
    private java.util.List<String> userIds;

    @Schema(description = "任务ID")
    private Long taskId;

    @Schema(description = "催办内容")
    private String content;

    @Schema(description = "订单ID")
    private String orderId;
}
