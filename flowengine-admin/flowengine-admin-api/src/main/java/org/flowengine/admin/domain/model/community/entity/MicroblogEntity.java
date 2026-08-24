package org.flowengine.admin.domain.model.community.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 微博实体 - 对应表 community_microblog
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("community_microblog")
public class MicroblogEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 微博内容 */
    private String content;

    /** 图片URL列表（逗号分隔） */
    private String images;

    /** 视频URL */
    private String videoUrl;

    /** 位置信息 */
    private String location;

    /** 用户ID */
    private Long userId;

    /** 用户名称 */
    private String userName;

    /** 用户头像 */
    private String userAvatar;

    /** 转发原微博ID */
    private Long forwardId;

    /** 原微博内容 */
    private String originalContent;

    /** 点赞数量 */
    private Integer likeCount;

    /** 评论数量 */
    private Integer commentCount;

    /** 转发数量 */
    private Integer forwardCount;

    /** 阅读数量 */
    private Integer viewCount;

    /** 微博状态：published-已发布 draft-草稿 deleted-已删除 */
    private String status;

    /** 是否置顶：0-否 1-是 */
    private String topFlag;

    /** 是否公开：0-私密 1-公开 */
    private String isPublic;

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
    public static final String STATUS_PUBLISHED = "published";
    public static final String STATUS_DRAFT = "draft";
    public static final String STATUS_DELETED = "deleted";

    public static final String TOP_FLAG_NO = "0";
    public static final String TOP_FLAG_YES = "1";

    public static final String IS_PUBLIC_NO = "0";
    public static final String IS_PUBLIC_YES = "1";

    public static final String AUDIT_STATUS_PENDING = "0";
    public static final String AUDIT_STATUS_PASS = "1";
    public static final String AUDIT_STATUS_REJECT = "2";
}
