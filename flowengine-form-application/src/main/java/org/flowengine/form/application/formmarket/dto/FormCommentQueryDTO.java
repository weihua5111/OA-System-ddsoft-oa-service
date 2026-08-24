package org.flowengine.form.application.formmarket.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 表单评论查询DTO
 */
@Data
@Schema(description = "表单评论查询DTO")
public class FormCommentQueryDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "页码")
    private Long pageNum = 1L;

    @Schema(description = "每页数量")
    private Long pageSize = 10L;

    @Schema(description = "排序字段")
    private String orderBy = "createTime";

    @Schema(description = "排序方向")
    private String sortDirection = "desc";
}
