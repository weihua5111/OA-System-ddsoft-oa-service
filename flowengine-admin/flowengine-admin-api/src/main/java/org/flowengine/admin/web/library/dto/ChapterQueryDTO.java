package org.flowengine.admin.web.library.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 章节查询DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "章节查询DTO")
public class ChapterQueryDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "页码")
    private Integer pageNum = 1;

    @Schema(description = "每页数量")
    private Integer pageSize = 10;

    @Schema(description = "电子书ID")
    private Long ebookId;

    @Schema(description = "父章节ID")
    private Long parentId;

    @Schema(description = "章节标题")
    private String chapterTitle;

    @Schema(description = "章节类型")
    private String chapterType;

    @Schema(description = "状态")
    private String status;
}
