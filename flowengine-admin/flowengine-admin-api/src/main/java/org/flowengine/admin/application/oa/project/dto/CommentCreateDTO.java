package org.flowengine.admin.application.oa.project.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 评论创建DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class CommentCreateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 任务ID */
    private String taskId;

    /** 评论内容 */
    private String content;

    /** 父评论ID */
    private String parentId;
}
