package org.flowengine.admin.application.oa.project.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 评论DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class CommentDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 评论ID */
    private String id;

    /** 任务ID */
    private String taskId;

    /** 评论内容 */
    private String content;

    /** 评论者ID */
    private Long createBy;

    /** 评论者名称 */
    private String createByName;

    /** 评论者头像 */
    private String createByPhoto;

    /** 评论时间 */
    private String createTime;

    /** 点赞数量 */
    private Integer likeCount;

    /** 是否已点赞 */
    private Boolean isLiked;

    /** 回复列表 */
    private java.util.List<CommentDTO> replies;
}
