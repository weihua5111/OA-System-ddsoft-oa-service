package org.flowengine.community.application.info.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

/**
 * 信息回复保存 DTO（发布一级/二级回复共用）
 *
 * @author flowengine
 * @since JDK 25
 */
@Getter
@Setter
@Schema(description = "信息回复保存")
public class InfoReplySaveDTO {

    /** 文章ID */
    @NotNull(message = "文章ID不能为空")
    @Schema(description = "文章ID", requiredMode = Schema.RequiredMode.REQUIRED)
    private Long articleId;

    /** 父回复ID（为空表示一级回复） */
    @Schema(description = "父回复ID")
    private Long replyId;

    /** 回复正文（富文本HTML） */
    @NotBlank(message = "回复内容不能为空")
    @Schema(description = "回复正文", requiredMode = Schema.RequiredMode.REQUIRED)
    private String content;

    /** 简单文本内容（去HTML，用于列表摘要/全文检索，可为空） */
    @Schema(description = "纯文本内容")
    private String handlerContent;

    /** @提醒用户列表(JSON数组[{userId,userName}]) */
    @Schema(description = "@提醒用户列表")
    private String users;

    /** 附件URL列表(JSON数组) */
    @Schema(description = "附件URL列表")
    private String fileUrls;

    /** 回复类型(1评论 2回复 3提问等，预留) */
    @Schema(description = "回复类型")
    private String type;
}