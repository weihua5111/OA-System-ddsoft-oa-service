package org.flowengine.formanalysis.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Builder;
import lombok.Data;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

/**
 * 指标配置请求 DTO
 * 
 * 20260417-陈伟华-表单分析模块：指标配置请求参数
 */
@Getter
@Setter
@Builder
@Schema(description = "指标配置请求参数")
public class IndicatorConfigRequestDTO {

    @Schema(description = "指标配置ID")
    private Long id;

    @Schema(description = "表单ID")
    private Integer formId;

    @NotBlank(message = "指标名称不能为空")
    @Schema(description = "指标名称", required = true)
    private String indicatorName;

    @NotBlank(message = "指标编码不能为空")
    @Schema(description = "指标编码", required = true)
    private String indicatorCode;

    @Schema(description = "指标类型: sum/count/avg/max/min/custom")
    private String indicatorType;

    @Schema(description = "指标描述")
    private String description;

    @Schema(description = "指标公式")
    private String formula;

    @Schema(description = "数据源字段")
    private String dataSourceField;

    @Schema(description = "聚合方式: sum/count/avg/max/min")
    private String aggregationType;

    @Schema(description = "时间粒度: day/week/month/quarter/year")
    private String timeGranularity;

    @Schema(description = "预警阈值")
    private Double warningThreshold;

    @Schema(description = "预警规则: gt/lt/eq/between")
    private String warningRule;

    @Schema(description = "通知方式: email/sms/dingtalk/wechat")
    private String notifyTypes;

    @Schema(description = "预警状态: normal/warning/critical")
    private String warningStatus;

    @Schema(description = "权限类型: public/department/private")
    private String permissionType;

    @Schema(description = "可见部门ID列表")
    private List<Long> visibleDeptIds;

    @Schema(description = "可见用户ID列表")
    private List<String> visibleUserIds;

    @Schema(description = "图表配置(JSON)")
    private String chartConfig;

    @Schema(description = "显示顺序")
    private Integer sortOrder;

    @Schema(description = "分类ID")
    private String categoryId;

    @Schema(description = "分类名称")
    private String categoryName;

    @Schema(description = "状态: 0-禁用 1-启用")
    private Integer status;

    @Builder.Default
    @Schema(description = "页码")
    private Integer pageNo = 1;

    @Builder.Default
    @Schema(description = "每页数量")
    private Integer pageSize = 10;
}