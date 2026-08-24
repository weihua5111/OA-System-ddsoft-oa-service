package org.flowengine.application.business.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 业务组合预览VO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "业务组合预览VO")
public class BusinessPortfolioPreviewVO {

    @Schema(description = "组合ID")
    private Long id;

    @Schema(description = "组合编码")
    private String portfolioCode;

    @Schema(description = "组合名称")
    private String portfolioName;

    @Schema(description = "组合图标")
    private String icon;

    @Schema(description = "组合描述")
    private String description;

    @Schema(description = "专题信息")
    private BusinessSpecialVO special;

    @Schema(description = "配置列表")
    private List<BusinessConfigVO> configs;

    @Schema(description = "统计信息")
    private PreviewStatsVO stats;

    @Data
    @Schema(description = "预览统计")
    public static class PreviewStatsVO {
        @Schema(description = "配置总数")
        private Integer configTotal;

        @Schema(description = "启用配置数")
        private Integer configEnabled;

        @Schema(description = "禁用配置数")
        private Integer configDisabled;
    }
}
