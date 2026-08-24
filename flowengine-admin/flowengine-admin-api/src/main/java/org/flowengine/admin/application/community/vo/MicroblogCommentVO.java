package org.flowengine.admin.application.community.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 微博评论VO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "微博评论VO")
public class MicroblogCommentVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "评论ID")
    private Long id;

    @Schema(description = "微博ID")
    private Long microblogId;

    @Schema(description = "评论内容")
    private String content;

    @Schema(description = "用户ID")
    private Long userId;

    @Schema(description = "用户名")
    private String userName;

    @Schema(description = "用户头像")
    private String userAvatar;

    @Schema(description = "回复ID")
    private Long replyId;

    @Schema(description = "被回复用户名")
    private String replyUserName;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;
}
