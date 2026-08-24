package org.flowengine.community.application.oa.taskcomment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 任务评论 VO
 */
@Data
@Schema(description = "任务评论")
public class TaskCommentVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "评论ID")
    private Long id;

    @Schema(description = "任务ID")
    private Long taskId;

    @Schema(description = "父评论ID")
    private Long parentId;

    @Schema(description = "评论内容")
    private String content;

    @Schema(description = "评论人ID")
    private String commentUserId;

    @Schema(description = "评论人名称")
    private String commentUserName;

    @Schema(description = "评论时间")
    private LocalDateTime commentTime;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;
}