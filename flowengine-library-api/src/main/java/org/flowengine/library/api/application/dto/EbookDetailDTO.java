package org.flowengine.library.api.application.dto;

import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 电子书详情DTO
 */
@Data
public class EbookDetailDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键ID */
    private String id;

    /** 电子书名称 */
    private String name;

    /** 电子书编码 */
    private String code;

    /** 分类ID */
    private String categoryId;

    /** 封面图片 */
    private String coverImage;

    /** 作者 */
    private String author;

    /** 出版社 */
    private String publisher;

    /** ISBN */
    private String isbn;

    /** 描述 */
    private String description;

    /** 排序 */
    private Integer sort;

    /** 状态(0-草稿 1-已发布) */
    private Integer status;

    /** 访问次数 */
    private Long visitCount;

    /** 阅读次数 */
    private Long readCount;

    /** 收藏次数 */
    private Long favoriteCount;

    /** 文件路径 */
    private String filePath;

    /** 文件大小 */
    private Long fileSize;

    /** 文件类型 */
    private String fileType;

    /** 章节数量 */
    private Integer chapterCount;

    /** 字数 */
    private Long wordCount;

    /** 权限类型(1-公开 2-私有 3-VIP) */
    private Integer permissionType;

    /** 可见部门ID列表(JSON字符串) */
    private String visibleDepts;

    /** 可见用户ID列表(JSON字符串) */
    private String visibleUsers;

    /** 标签列表 */
    private String tags;

    /** 备注 */
    private String remarks;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
