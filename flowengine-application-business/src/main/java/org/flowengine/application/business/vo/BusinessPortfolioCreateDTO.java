package org.flowengine.application.business.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.util.List;

/**
 * 业务组合创建DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "业务组合创建DTO")
public class BusinessPortfolioCreateDTO {

    @Schema(description = "组合编码")
    @NotBlank(message = "组合编码不能为空")
    private String portfolioCode;

    @Schema(description = "组合名称")
    @NotBlank(message = "组合名称不能为空")
    private String portfolioName;

    @Schema(description = "组合类型：1-标准组合 2-定制组合")
    private Integer portfolioType = 1;

    @Schema(description = "组合图标")
    private String icon;

    @Schema(description = "关联的业务专题ID列表")
    private List<Long> specialIds;

    @Schema(description = "组合描述")
    private String description;

    @Schema(description = "预览图")
    private String previewImage;

    @Schema(description = "排序")
    private Integer sort = 0;

    @Schema(description = "状态（0-禁用 1-启用）")
    private Integer status = 1;

    @Schema(description = "备注")
    private String remark;
}
