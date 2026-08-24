package org.flowengine.admin.domain.model.library.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 电子书章节实体
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("sys_ebook_chapter")
public class EbookChapterPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    // ==================== 主键 ====================
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    // ==================== 关联信息 ====================
    /** 电子书ID */
    private Long ebookId;

    /** 父章节ID（用于章节树结构） */
    private Long parentId;

    // ==================== 基本信息 ====================
    /** 章节标题 */
    private String chapterTitle;

    /** 章节编号 */
    private Integer chapterNo;

    /** 章节内容 */
    private String content;

    /** 章节摘要 */
    private String summary;

    // ==================== 章节配置 ====================
    /** 章节类型：chapter-章节，section-小节 */
    private String chapterType;

    /** 是否免费试读 */
    private Integer isFreeRead;

    /** 排序 */
    private Integer sort;

    // ==================== 统计信息 ====================
    /** 阅读次数 */
    private Long viewCount;

    /** 字数 */
    private Integer wordCount;

    // ==================== 状态配置 ====================
    /** 状态：draft-草稿，published-已发布 */
    private String status;

    /** 是否VIP章节 */
    private Integer isVipChapter;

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
    public static final String TYPE_CHAPTER = "chapter";
    public static final String TYPE_SECTION = "section";

    public static final String STATUS_DRAFT = "draft";
    public static final String STATUS_PUBLISHED = "published";
}

