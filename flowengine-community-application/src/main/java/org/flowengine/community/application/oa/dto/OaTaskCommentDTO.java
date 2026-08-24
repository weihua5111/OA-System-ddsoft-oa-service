package org.flowengine.community.application.oa.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 任务评论DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@lombok.Data
public final class OaTaskCommentDTO {

    /** 评论ID(更新时必填) */
    private String id;

    /** 任务ID */
    @NotBlank(message = "任务ID不能为空")
    private String taskId;

    /** 评论类型: 1评论 2总结 3完成 */
    @NotBlank(message = "评论类型不能为空")
    private String commentType;

    /** 评论内容 */
    @NotBlank(message = "评论内容不能为空")
    @Size(max = 2000, message = "评论内容长度不能超过2000")
    private String comment;

    /** 备注 */
    @Size(max = 500, message = "备注长度不能超过500")
    private String memo;

    /** 父评论ID(用于回复) */
    private String parentId;

    /** @用户ID列表 */
    private String[] atUserIds;

    /** @用户名称列表 */
    private String[] atUserNames;

    /** 附件列表 */
    private String attachments;
}
