package org.flowengine.form.domain.model.aggregate;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 表单评论聚合根
 *
 * @author 陈伟华
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("fe_form_comment")
public class FormComment implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private String id;

    /** 表单ID */
    private String formId;

    /** 评论用户ID */
    private Long userId;

    /** 评论用户名 */
    private String userName;

    /** 评论用户头像 */
    private String userAvatar;

    /** 评论内容 */
    private String content;

    /** 父评论ID（用于回复） */
    private String parentId;

    /** 评分（1-5星） */
    private Integer rating;

    /** 状态: active-正常, deleted-已删除 */
    private String status;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    @TableLogic
    private Integer delFlag;
}
