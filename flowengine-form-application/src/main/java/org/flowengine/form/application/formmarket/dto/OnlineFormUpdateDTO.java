package org.flowengine.form.application.formmarket.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 在线表单更新DTO
 */
@Data
@Schema(description = "在线表单更新DTO")
public class OnlineFormUpdateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "表单名称")
    private String name;

    @Schema(description = "表单描述")
    private String description;

    @Schema(description = "封面图")
    private String coverImage;

    @Schema(description = "分类ID")
    private String categoryId;

    @Schema(description = "设计内容(JSON)")
    private String designContent;

    @Schema(description = "Schema内容(JSON)")
    private String schemaContent;

    @Schema(description = "标签")
    private String tags;
}
