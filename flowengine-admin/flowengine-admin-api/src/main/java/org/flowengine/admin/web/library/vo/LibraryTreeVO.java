package org.flowengine.admin.web.library.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 知识库树形VO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "知识库树形VO")
public class LibraryTreeVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "知识库ID")
    private Long id;

    @Schema(description = "知识库名称")
    private String libraryName;

    @Schema(description = "知识库编码")
    private String libraryCode;

    @Schema(description = "父ID")
    private Long parentId;

    @Schema(description = "排序")
    private Integer sort;

    @Schema(description = "子节点")
    private List<LibraryTreeVO> children = new ArrayList<>();
}
