package org.flowengine.library.api.application.dto;

import lombok.Data;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.io.Serializable;
import java.util.List;

/**
 * 文档查询DTO
 */
@Data
public class DocumentQueryDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 文档标题 */
    private String title;

    /** 文档编码 */
    private String code;

    /** 知识库ID */
    private String libraryId;

    /** 分类ID */
    private String categoryId;

    /** 父文档ID */
    private String parentId;

    /** 文档类型 */
    private Integer docType;

    /** 状态 */
    private Integer status;

    /** 作者 */
    private String author;

    /** 关键词 */
    private String keywords;

    /** 页码 */
    private Integer pageNo = 1;

    /** 每页大小 */
    private Integer pageSize = 10;
}
