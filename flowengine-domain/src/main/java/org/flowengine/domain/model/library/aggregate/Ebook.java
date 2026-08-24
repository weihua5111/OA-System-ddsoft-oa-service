package org.flowengine.domain.model.library.aggregate;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 电子书实体
 *
 * @author 陈伟华
 * @since JDK 25
 * @note 20260409-AI优化：移除 MyBatis-Plus 注解，保持领域模型纯净
 */
@Data
public class Ebook implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    private String id;

    /** 电子书名称 */
    private String ebookName;

    /** 电子书编码 */
    private String ebookCode;

    /** 分类ID */
    private String categoryId;

    /** 封面图 */
    private String coverImage;

    /** 作者 */
    private String author;

    /** 译者 */
    private String translator;

    /** 出版社 */
    private String publisher;

    /** 出版日期 */
    private LocalDate publishDate;

    /** ISBN号 */
    private String isbn;

    /** 简介描述 */
    private String description;

    /** 目录结构(JSON) */
    private String toc;

    /** 章节数量 */
    private Integer docCount;

    /** 章数 */
    private Integer chapterCount;

    /** 总页数 */
    private Integer pageCount;

    /** 总字数 */
    private Integer wordCount;

    /** 浏览次数 */
    private Integer viewCount;

    /** 阅读次数 */
    private Integer readCount;

    /** 收藏次数 */
    private Integer collectCount;

    /** 下载次数 */
    private Integer downloadCount;

    /** 分享次数 */
    private Integer shareCount;

    /** 评分 */
    private BigDecimal rating;

    /** 评分人数 */
    private Integer ratingCount;

    /** 标签 */
    private String tags;

    /** 语言 */
    private String language;

    /** 是否精选 */
    private String isFeatured;

    /** 是否置顶 */
    private String isTop;

    /** 是否免费: 0-付费 1-免费 */
    private String isFree;

    /** 价格 */
    private BigDecimal price;

    /** 所需积分 */
    private Integer requirePoints;

    /** 封面文件ID */
    private String coverFileId;

    /** 电子书文件ID */
    private String fileId;

    /** 文件URL */
    private String fileUrl;

    /** 文件大小 */
    private Long fileSize;

    /** 文件格式: epub/pdf/mobi/azw3 */
    private String fileFormat;

    /** 发布状态: 0-草稿 1-已发布 2-已下架 */
    private String publishStatus;

    /** 审核状态 */
    private String auditStatus;

    /** 发布时间 */
    private LocalDateTime publishTime;

    /** 创建用户ID */
    private Long userId;

    /** 创建用户名 */
    private String userName;

    /** 部门ID */
    private Long deptId;

    /** 部门名称 */
    private String deptName;

    /** 状态: 0-禁用 1-启用 */
    private String status;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 删除标志: 0-正常 1-删除 */
    private String delFlag;

    /** 备注 */
    private String remark;
}
