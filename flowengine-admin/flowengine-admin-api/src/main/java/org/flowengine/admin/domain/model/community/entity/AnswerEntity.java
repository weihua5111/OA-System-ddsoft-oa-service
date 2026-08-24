package org.flowengine.admin.domain.model.community.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 问答回答实体 - 对应表 community_answer
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("community_answer")
public class AnswerEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 问题ID */
    private Long questionId;

    /** 回答内容 */
    private String content;

    /** 用户ID */
    private Long userId;

    /** 用户名称 */
    private String userName;

    /** 用户头像 */
    private String userAvatar;

    /** 点赞数量 */
    private Integer likeCount;

    /** 是否被采纳：0-否 1-是 */
    private String isAccepted;

    /** 评论数量 */
    private Integer commentCount;

    /** 创建人 */
    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新人 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 删除标志 */
    @TableLogic
    private String delFlag;

    /** 租户编码 */
    private String tenantCode;

    // ==================== 常量定义 ====================
    public static final String IS_ACCEPTED_NO = "0";
    public static final String IS_ACCEPTED_YES = "1";
}
