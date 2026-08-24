package org.flowengine.library.api.application.dto;

import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 文档详情DTO
 */
@Data
public class DocumentDetailDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键ID */
    private String id;

    /** 文档标题 */
    private String title;

    /** 文档编码 */
    private String code;

    /** 知识库ID */
    private String libraryId;

    /** 知识库名称 */
    private String libraryName;

    /** 分类ID */
    private String categoryId;

    /** 父文档ID */
    private String parentId;

    /** 父文档标题 */
    private String parentTitle;

    /** 文档类型(1-富文本 2-Markdown 3-附件) */
    private Integer docType;

    /** 摘要 */
    private String summary;

    /** 封面图片 */
    private String coverImage;

    /** 排序 */
    private Integer sort;

    /** 状态(0-草稿 1-已发布) */
    private Integer status;

    /** 访问次数 */
    private Long visitCount;

    /** 点赞次数 */
    private Long likeCount;

    /** 评论次数 */
    private Long commentCount;

    /** 版本号 */
    private Integer version;

    /** 来源 */
    private String source;

    /** 作者 */
    private String author;

    /** 关键词 */
    private String keywords;

    /** 标签列表 */
    private String tags;

    /** 附件列表(JSON字符串) */
    private String attachments;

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
