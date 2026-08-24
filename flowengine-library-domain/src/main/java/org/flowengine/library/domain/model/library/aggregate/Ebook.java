package org.flowengine.library.domain.model.library.aggregate;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 电子书聚合根（DDD 领域模型）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class Ebook implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;
    private String name;
    private String code;
    private String author;
    private String translator;
    private String publisher;
    private LocalDateTime publishDate;
    private String isbn;
    private String description;
    private String coverImage;
    private String category;
    private String tags;
    private String summary;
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
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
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
