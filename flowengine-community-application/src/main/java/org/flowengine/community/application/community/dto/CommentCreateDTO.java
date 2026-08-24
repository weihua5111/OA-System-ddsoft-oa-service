package org.flowengine.community.application.community.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * 评论创建DTO
 */
@Schema(description = "评论创建")
public class CommentCreateDTO {

    /** 文章ID */
    @NotNull(message = "文章ID不能为空")
    @Schema(description = "文章ID")
    private Long articleId;

    /** 回复ID（顶级评论为空，回复评论时填被回复的评论ID） */
    @Schema(description = "回复ID")
    private Long replyId;

    /** 评论内容 */
    @NotBlank(message = "评论内容不能为空")
    @Schema(description = "评论内容")
    private String content;

    public CommentCreateDTO() {
    }

    public Long getArticleId() {
        return articleId;
    }

    public void setArticleId(Long articleId) {
        this.articleId = articleId;
    }

    public Long getReplyId() {
        return replyId;
    }

    public void setReplyId(Long replyId) {
        this.replyId = replyId;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }
}
