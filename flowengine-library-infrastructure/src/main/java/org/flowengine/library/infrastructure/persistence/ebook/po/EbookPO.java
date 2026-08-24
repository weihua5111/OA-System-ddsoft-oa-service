package org.flowengine.library.infrastructure.persistence.ebook.po;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 电子书持久化对象
 *
 * @author 陈伟华
 */
@Data
@TableName("sys_ebook")
public class EbookPO implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String ebookName;

    private String ebookCode;

    private String author;

    private String translator;

    private String publisher;

    private LocalDateTime publishDate;

    private String description;

    private String coverImage;

    private String category;

    private String tags;

    private String summary;

    private String isbn;

    private String format;

    private Long fileSize;

    private String filePath;

    private BigDecimal price;

    private BigDecimal originalPrice;

    private Long viewCount;

    private Long readCount;

    private Long downloadCount;

    private Double score;

    private Integer scoreCount;

    private Integer chapterCount;

    private Long wordCount;

    private String status;

    private Integer publishStatus;

    private Integer isFree;

    private String accessLevel;

    private LocalDateTime publishTime;

    private LocalDateTime offlineTime;

    private Integer sort;

    private String remark;

    private Long tenantId;

    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableLogic
    private Integer delFlag;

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
