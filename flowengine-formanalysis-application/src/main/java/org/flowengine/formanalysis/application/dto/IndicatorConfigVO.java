package org.flowengine.formanalysis.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 指标配置响应 VO
 * 
 * 20260417-陈伟华-表单分析模块：指标配置返回数据
 */
@Data
@Builder
@Schema(description = "指标配置响应数据")
public class IndicatorConfigVO {

    @Schema(description = "指标配置ID")
    private Long id;

    @Schema(description = "表单ID")
    private Integer formId;

    @Schema(description = "表单名称")
    private String formName;

    @Schema(description = "指标名称")
    private String indicatorName;

    @Schema(description = "指标编码")
    private String indicatorCode;

    @Schema(description = "指标类型")
    private String indicatorType;

    @Schema(description = "指标描述")
    private String description;

    @Schema(description = "指标公式")
    private String formula;

    @Schema(description = "数据源字段")
    private String dataSourceField;

    @Schema(description = "聚合方式")
    private String aggregationType;

    @Schema(description = "时间粒度")
    private String timeGranularity;

    @Schema(description = "预警阈值")
    private Double warningThreshold;

    @Schema(description = "预警规则")
    private String warningRule;

    @Schema(description = "通知方式")
    private String notifyTypes;

    @Schema(description = "预警状态")
    private String warningStatus;

    @Schema(description = "是否关注")
    private Boolean isFollowed;

    @Schema(description = "关注用户数")
    private Integer followCount;

    @Schema(description = "权限类型")
    private String permissionType;

    @Schema(description = "图表配置")
    private String chartConfig;

    @Schema(description = "显示顺序")
    private Integer sortOrder;

    @Schema(description = "状态")
    private Integer status;

    @Schema(description = "分类ID")
    private String categoryId;

    @Schema(description = "分类名称")
    private String categoryName;

    @Schema(description = "创建人")
    private String createBy;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新人")
    private String updateBy;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;
}