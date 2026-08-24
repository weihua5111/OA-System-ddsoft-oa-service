package org.flowengine.admin.domain.model.community.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 作品集实体 - 对应表 community_collected_works
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("community_collected_works")
public class CollectedWorksEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 作品集标题 */
    private String title;

    /** 封面图片 */
    private String coverImage;

    /** 作品简介 */
    private String description;

    /** 分类：小说/散文/诗歌/技术文档/其他 */
    private String category;

    /** 标签列表（逗号分隔） */
    private String tags;

    /** 用户ID */
    private Long userId;

    /** 用户名称 */
    private String userName;

    /** 用户头像 */
    private String userAvatar;

    /** 作品数量 */
    private Integer itemCount;

    /** 阅读数量 */
    private Integer viewCount;

    /** 收藏数量 */
    private Integer collectCount;

    /** 点赞数量 */
    private Integer likeCount;

    /** 平均评分 */
    private BigDecimal scoreAvg;

    /** 评分人数 */
    private Integer scoreCount;

    /** 总字数 */
    private Integer wordCount;

    /** 作品状态：draft-草稿 published-已发布 */
    private String status;

    /** 是否公开：0-私密 1-公开 */
    private String isPublic;

    /** 是否推荐：0-否 1-是 */
    private String isRecommend;

    /** 是否置顶：0-否 1-是 */
    private String topFlag;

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
    public static final String STATUS_DRAFT = "draft";
    public static final String STATUS_PUBLISHED = "published";

    public static final String IS_PUBLIC_NO = "0";
    public static final String IS_PUBLIC_YES = "1";

    public static final String IS_RECOMMEND_NO = "0";
    public static final String IS_RECOMMEND_YES = "1";

    public static final String TOP_FLAG_NO = "0";
    public static final String TOP_FLAG_YES = "1";

    public static final String AUDIT_STATUS_PENDING = "0";
    public static final String AUDIT_STATUS_PASS = "1";
    public static final String AUDIT_STATUS_REJECT = "2";
}
