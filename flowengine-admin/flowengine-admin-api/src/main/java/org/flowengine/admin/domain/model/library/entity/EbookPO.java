package org.flowengine.admin.domain.model.library.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 电子书实体
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("sys_ebook")
public class EbookPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    // ==================== 主键 ====================
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    // ==================== 基本信息 ====================
    /** 电子书名称 */
    private String ebookName;

    /** 电子书编码 */
    private String ebookCode;

    /** 作者 */
    private String author;

    /** 译者 */
    private String translator;

    /** 出版社 */
    private String publisher;

    /** 出版日期 */
    private LocalDateTime publishDate;

    /** 电子书描述 */
    private String description;

    /** 封面图片 */
    private String coverImage;

    /** 分类 */
    private String category;

    /** 标签（逗号分隔） */
    private String tags;

    // ==================== 内容配置 ====================
    /** 电子书简介 */
    private String summary;

    /** ISBN号 */
    private String isbn;

    /** 电子书格式：epub、pdf、mobi */
    private String format;

    /** 文件大小（字节） */
    private Long fileSize;

    /** 文件路径 */
    private String filePath;

    // ==================== 价格配置 ====================
    /** 价格 */
    private BigDecimal price;

    /** 原价 */
    private BigDecimal originalPrice;

    // ==================== 统计信息 ====================
    /** 浏览次数 */
    private Long viewCount;

    /** 阅读次数 */
    private Long readCount;

    /** 下载次数 */
    private Long downloadCount;

    /** 评分 */
    private Double score;

    /** 评分人数 */
    private Integer scoreCount;

    /** 章节数量 */
    private Integer chapterCount;

    /** 字数 */
    private Long wordCount;

    // ==================== 状态配置 ====================
    /** 状态：draft-草稿，published-已发布，offline-已下架 */
    private String status;

    /** 发布状态：0-未发布，1-已发布 */
    private Integer publishStatus;

    /** 是否免费：0-付费，1-免费 */
    private Integer isFree;

    /** 访问权限：public-公开，private-私有，会员-vip */
    private String accessLevel;

    // ==================== 时间信息 ====================
    /** 发布时间 */
    private LocalDateTime publishTime;

    /** 下架时间 */
    private LocalDateTime offlineTime;

    // ==================== 排序配置 ====================
    /** 排序 */
    private Integer sort;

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
    public static final String STATUS_DRAFT = "draft";
    public static final String STATUS_PUBLISHED = "published";
    public static final String STATUS_OFFLINE = "offline";

    public static final String FORMAT_EPUB = "epub";
    public static final String FORMAT_PDF = "pdf";
    public static final String FORMAT_MOBI = "mobi";

    public static final String ACCESS_PUBLIC = "public";
    public static final String ACCESS_PRIVATE = "private";
    public static final String ACCESS_VIP = "vip";
}

