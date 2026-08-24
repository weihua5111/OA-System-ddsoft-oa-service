package org.flowengine.admin.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 价格查询 DTO
 */
@Data
@Schema(description = "价格查询参数")
public class PriceQueryDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "当前页码", example = "1")
    private Integer pageNum = 1;

    @Schema(description = "每页数量", example = "10")
    private Integer pageSize = 10;

    @Schema(description = "价格名称")
    private String name;

    @Schema(description = "产品名称")
    private String productName;

    @Schema(description = "创建者")
    private String createBy;

    @Schema(description = "状态: 0-上线, 1-下线")
    private Integer state;
}
