package org.flowengine.admin.web.library.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 文档树形VO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "文档树形VO")
public class DocumentTreeVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "文档ID")
    private Long id;

    @Schema(description = "知识库ID")
    private Long libraryId;

    @Schema(description = "父文档ID")
    private Long parentId;

    @Schema(description = "文档标题")
    private String title;

    @Schema(description = "文档类型")
    private String documentType;

    @Schema(description = "排序")
    private Integer sort;

    @Schema(description = "状态")
    private String status;

    @Schema(description = "是否置顶")
    private String isTop;

    @Schema(description = "子节点")
    private List<DocumentTreeVO> children = new ArrayList<>();
}
