package org.flowengine.community.application.oa.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 任务评论 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "任务评论DTO")
public class OaTaskCommentDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "评论ID")
    private Long id;

    @Schema(description = "任务ID")
    private Long taskId;

    @Schema(description = "评论内容")
    private String content;

    @Schema(description = "父评论ID")
    private Long parentId;

    @Schema(description = "评论")
    private String comment;

    @Schema(description = "艾特用户ID列表")
    private java.util.List<String> atUserIds;

    @Schema(description = "艾特用户名列表")
    private java.util.List<String> atUserNames;
}
