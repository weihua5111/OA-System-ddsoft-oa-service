package org.flowengine.community.application.community.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 评论创建 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "评论创建DTO")
public class CommentCreateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotBlank(message = "评论内容不能为空")
    @Size(max = 2000, message = "评论内容长度不能超过2000")
    @Schema(description = "评论内容")
    private String content;

    @Schema(description = "文章ID")
    private Long articleId;

    @Schema(description = "父评论ID（回复时传入）")
    private Long parentId;

    @Schema(description = "回复目标用户ID")
    private String replyToUserId;

    @Schema(description = "回复评论ID")
    private Long replyToCommentId;

    @Schema(description = "附件URLs")
    private String fileUrls;

    @Schema(description = "是否异步发送通知")
    private Integer asyncNotify = 1;
}