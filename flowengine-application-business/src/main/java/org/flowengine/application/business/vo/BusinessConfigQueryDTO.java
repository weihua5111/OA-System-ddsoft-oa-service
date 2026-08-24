package org.flowengine.application.business.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 业务配置查询DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "业务配置查询DTO")
public class BusinessConfigQueryDTO {

    @Schema(description = "当前页码")
    private Integer pageNo = 1;

    @Schema(description = "每页大小")
    private Integer pageSize = 10;

    @Schema(description = "配置编码")
    private String configCode;

    @Schema(description = "配置名称")
    private String configName;

    @Schema(description = "配置分类ID")
    private Long categoryId;

    @Schema(description = "业务组合ID")
    private Long portfolioId;

    @Schema(description = "配置类型")
    private String configType;

    @Schema(description = "配置分组")
    private String configGroup;

    @Schema(description = "状态")
    private Integer status;

    @Schema(description = "关键字搜索")
    private String keyword;
}
