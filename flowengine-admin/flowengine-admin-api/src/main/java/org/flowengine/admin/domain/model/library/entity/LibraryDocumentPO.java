package org.flowengine.admin.domain.model.library.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 知识库文档实体
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("sys_library_document")
public class LibraryDocumentPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    // ==================== 主键 ====================
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    // ==================== 关联信息 ====================
    /** 知识库ID */
    private Long libraryId;

    /** 父文档ID（用于文档树结构） */
    private Long parentId;

    // ==================== 基本信息 ====================
    /** 文档标题 */
    private String title;

    /** 文档内容 */
    private String content;

    /** 文档摘要 */
    private String summary;

    /** 封面图片 */
    private String coverImage;

    // ==================== 文档配置 ====================
    /** 文档类型：markdown- Markdown，html-富文本，link-外部链接 */
    private String documentType;

    /** 外部链接URL */
    private String externalUrl;

    /** 排序 */
    private Integer sort;

    // ==================== 统计信息 ====================
    /** 浏览次数 */
    private Long viewCount;

    /** 点赞次数 */
    private Long likeCount;

    // ==================== 状态配置 ====================
    /** 状态：draft-草稿，published-已发布，offline-已下架 */
    private String status;

    /** 是否置顶 */
    private String isTop;

    /** 是否推荐 */
    private String isRecommend;

    // ==================== SEO配置 ====================
    /** SEO标题 */
    private String seoTitle;

    /** SEO关键词 */
    private String seoKeywords;

    /** SEO描述 */
    private String seoDescription;

    // ==================== 扩展配置 ====================
    /** 扩展字段1 */
    private String extend1;

    /** 扩展字段2 */
    private String extend2;

    /** 扩展字段3 */
    private String extend3;

    // ==================== 通用字段 ====================
    /** 备注 */
    private String remark;

    /** 租户ID */
    private Long tenantId;

    /** 创建者 */
    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新者 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 删除标志，0-未删除，1-已删除 */
    @TableLogic
    private String delFlag;

    // ==================== 常量定义 ====================
    public static final String TYPE_MARKDOWN = "markdown";
    public static final String TYPE_HTML = "html";
    public static final String TYPE_LINK = "link";

    public static final String STATUS_DRAFT = "draft";
    public static final String STATUS_PUBLISHED = "published";
    public static final String STATUS_OFFLINE = "offline";
}

