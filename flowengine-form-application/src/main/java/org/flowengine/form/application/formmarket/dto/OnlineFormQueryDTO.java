package org.flowengine.form.application.formmarket.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 在线表单查询DTO
 */
@Data
@Schema(description = "在线表单查询DTO")
public class OnlineFormQueryDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "页码")
    private Long pageNum = 1L;

    @Schema(description = "每页数量")
    private Long pageSize = 10L;

    @Schema(description = "关键词")
    private String keyword;

    @Schema(description = "分类ID")
    private String categoryId;

    @Schema(description = "发布状态")
    private String status;

    @Schema(description = "排序字段")
    private String orderBy = "updateTime";

    @Schema(description = "排序方向")
    private String sortDirection = "desc";
}
