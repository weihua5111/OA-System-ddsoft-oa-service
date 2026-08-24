package org.flowengine.admin.domain.model.community.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 作品集作品实体 - 对应表 community_collected_works_item
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("community_collected_works_item")
public class CollectedWorksItemEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 作品集ID */
    private Long worksId;

    /** 作品标题 */
    private String title;

    /** 作品内容 */
    private String content;

    /** 作品封面 */
    private String coverImage;

    /** 作品简介 */
    private String description;

    /** 章节序号 */
    private Integer sortOrder;

    /** 字数 */
    private Integer wordCount;

    /** 阅读数量 */
    private Integer viewCount;

    /** 点赞数量 */
    private Integer likeCount;

    /** 评论数量 */
    private Integer commentCount;

    /** 作品状态：draft-草稿 published-已发布 */
    private String status;

    /** 是否免费：0-付费 1-免费 */
    private String isFree;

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

    public static final String IS_FREE_NO = "0";
    public static final String IS_FREE_YES = "1";
}
