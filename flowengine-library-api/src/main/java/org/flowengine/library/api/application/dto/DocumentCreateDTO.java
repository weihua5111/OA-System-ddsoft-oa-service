package org.flowengine.library.api.application.dto;

import lombok.Data;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.io.Serializable;
import java.util.List;

/**
 * 文档创建DTO
 */
@Data
public class DocumentCreateDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 文档ID（更新时使用） */
    private String id;

    /** 创建者（更新时传入） */
    private String createBy;

    /** 文档标题 */
    @NotBlank(message = "文档标题不能为空")
    private String title;

    /** 文档编码 */
    private String code;

    /** 知识库ID */
    @NotBlank(message = "知识库ID不能为空")
    private String libraryId;

    /** 分类ID */
    private String categoryId;

    /** 父文档ID */
    private String parentId;

    /** 文档类型(1-富文本 2-Markdown 3-附件) */
    @NotNull(message = "文档类型不能为空")
    private Integer docType = 1;

    /** 内容 */
    private String content;

    /** 摘要 */
    private String summary;

    /** 封面图片 */
    private String coverImage;

    /** 排序 */
    private Integer sort = 0;

    /** 状态(0-草稿 1-已发布) */
    private Integer status = 0;

    /** 来源 */
    private String source;

    /** 作者 */
    private String author;

    /** 关键词 */
    private String keywords;

    /** 标签列表 */
    private List<String> tags;

    /** 附件列表 */
    private List<DocumentAttachmentDTO> attachments;

    /** 备注 */
    private String remarks;
}

/**
 * 文档附件DTO
 */
@Data
class DocumentAttachmentDTO implements Serializable {
    private static final long serialVersionUID = 1L;
    private String fileName;
    private String filePath;
    private Long fileSize;
    private String fileType;
}
