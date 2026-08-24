package org.flowengine.admin.domain.model.community.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 问卷调查实体 - 对应表 community_questionnaire
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("community_questionnaire")
public class QuestionnaireEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 问卷标题 */
    private String title;

    /** 问卷描述 */
    private String description;

    /** 封面图片 */
    private String coverImage;

    /** 用户ID */
    private Long userId;

    /** 用户名称 */
    private String userName;

    /** 用户头像 */
    private String userAvatar;

    /** 问卷状态：draft-草稿 published-已发布 closed-已关闭 */
    private String status;

    /** 开始时间 */
    private LocalDateTime startTime;

    /** 结束时间 */
    private LocalDateTime endTime;

    /** 是否匿名：0-否 1-是 */
    private String isAnonymous;

    /** 允许重复回答：0-否 1-是 */
    private String allowMultiple;

    /** 浏览数量 */
    private Integer viewCount;

    /** 回答数量 */
    private Integer answerCount;

    /** 发布时间 */
    private LocalDateTime publishTime;

    /** 关闭时间 */
    private LocalDateTime closeTime;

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
    public static final String STATUS_DRAFT = "draft";
    public static final String STATUS_PUBLISHED = "published";
    public static final String STATUS_CLOSED = "closed";

    public static final String IS_ANONYMOUS_NO = "0";
    public static final String IS_ANONYMOUS_YES = "1";

    public static final String ALLOW_MULTIPLE_NO = "0";
    public static final String ALLOW_MULTIPLE_YES = "1";
}
