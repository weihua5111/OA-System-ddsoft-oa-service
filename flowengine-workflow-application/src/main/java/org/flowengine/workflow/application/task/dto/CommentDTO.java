package org.flowengine.workflow.application.task.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 任务评论/批示DTO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@Schema(description = "任务评论/批示")
public class CommentDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "评论ID")
    private String id;

    @Schema(description = "用户ID")
    private String userId;

    @Schema(description = "用户名称")
    private String userName;

    @Schema(description = "评论时间")
    private LocalDateTime time;

    @Schema(description = "评论消息/内容")
    private String message;

    @Schema(description = "评论类型: comment-普通评论, attachment-附件")
    private String type;
}
