package org.flowengine.community.application.oa.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 评论DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "评论DTO")
public class CommentDTO {
    @Schema(description = "评论ID") private String id;
    @Schema(description = "评论内容") private String content;
    @Schema(description = "用户ID") private String userId;
    @Schema(description = "用户名称") private String userName;
    @Schema(description = "用户头像") private String userPhoto;
    @Schema(description = "创建时间") private java.time.LocalDateTime createTime;
    @Schema(description = "点赞数") private int likeCount;
    @Schema(description = "回复数") private int replyCount;
    @Schema(description = "子评论列表") private java.util.List<CommentDTO> children;
}