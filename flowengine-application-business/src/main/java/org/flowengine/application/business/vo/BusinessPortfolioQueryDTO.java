package org.flowengine.application.business.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 业务组合查询DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "业务组合查询DTO")
public class BusinessPortfolioQueryDTO {

    @Schema(description = "当前页码")
    private Integer pageNo = 1;

    @Schema(description = "每页大小")
    private Integer pageSize = 10;

    @Schema(description = "组合编码")
    private String portfolioCode;

    @Schema(description = "组合名称")
    private String portfolioName;

    @Schema(description = "组合类型")
    private Integer portfolioType;

    @Schema(description = "业务专题ID")
    private Long specialId;

    @Schema(description = "状态")
    private Integer status;

    @Schema(description = "关键字搜索")
    private String keyword;
}
