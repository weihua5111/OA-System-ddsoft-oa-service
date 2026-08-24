package org.flowengine.admin.domain.model.community.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 问答问题实体 - 对应表 community_question
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("community_question")
public class QuestionEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 问题标题 */
    private String title;

    /** 问题内容 */
    private String content;

    /** 问题分类 */
    private String category;

    /** 标签列表（逗号分隔） */
    private String tags;

    /** 用户ID */
    private Long userId;

    /** 用户名称 */
    private String userName;

    /** 用户头像 */
    private String userAvatar;

    /** 问题状态：open-开放 closed-已关闭 */
    private String status;

    /** 浏览数量 */
    private Integer viewCount;

    /** 回答数量 */
    private Integer answerCount;

    /** 点赞数量 */
    private Integer likeCount;

    /** 收藏数量 */
    private Integer collectCount;

    /** 悬赏积分，0 表示无悬赏 */
    private Integer rewardPoints;

    /** 是否已采纳答案：0-否 1-是 */
    private String hasAccepted;

    /** 是否置顶：0-否 1-是 */
    private String topFlag;

    /** 是否精华：0-否 1-是 */
    private String eliteFlag;

    /** 审核状态：0-待审核 1-通过 2-驳回 */
    private String auditStatus;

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
    public static final String STATUS_OPEN = "open";
    public static final String STATUS_CLOSED = "closed";

    public static final String HAS_ACCEPTED_NO = "0";
    public static final String HAS_ACCEPTED_YES = "1";

    public static final String TOP_FLAG_NO = "0";
    public static final String TOP_FLAG_YES = "1";

    public static final String ELITE_FLAG_NO = "0";
    public static final String ELITE_FLAG_YES = "1";

    public static final String AUDIT_STATUS_PENDING = "0";
    public static final String AUDIT_STATUS_PASS = "1";
    public static final String AUDIT_STATUS_REJECT = "2";
}
