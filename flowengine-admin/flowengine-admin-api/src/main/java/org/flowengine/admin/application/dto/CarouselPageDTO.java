package org.flowengine.admin.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 轮播图分页查询DTO
 */
@Data
@Schema(description = "轮播图分页查询DTO")
public class CarouselPageDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "页码")
    private Integer pageNum = 1;

    @Schema(description = "每页数量")
    private Integer pageSize = 10;

    @Schema(description = "轮播图名称")
    private String name;

    @Schema(description = "类型")
    private String type;

    @Schema(description = "状态")
    private Integer status;
}
