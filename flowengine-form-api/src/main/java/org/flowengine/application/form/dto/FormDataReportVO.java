package org.flowengine.application.form.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 20260402-表单数据报表 VO
 * 迁移自 jeespring-formdesign/FormDesign.java
 */
@Data
@Schema(description = "表单数据报表返回对象")
public class FormDataReportVO {

    @Schema(description = "表单ID")
    private Integer formId;

    @Schema(description = "表单名称")
    private String formName;

    @Schema(description = "表单版本")
    private Integer formVersion;

    @Schema(description = "数据周期")
    private String dataPeriod;

    @Schema(description = "单字段名")
    private String oneField;

    @Schema(description = "计量单位")
    private String oneUnit;

    @Schema(description = "风险提示")
    private String riskWarning;

    @Schema(description = "预警周期")
    private Long warningCycle;

    @Schema(description = "数据总量")
    private Long dataCount;

    @Schema(description = "是否有导出明细按钮权限")
    private Boolean hasExportDetailsButton;

    @Schema(description = "趋势数据")
    private Object trendData;

    @Schema(description = "组成数据")
    private Object compositionData;

    @Schema(description = "是否关注")
    private Boolean ifFollowWithInterest;

    @Schema(description = "完成度")
    private String percentageComplianceValue;

    @Schema(description = "当期值")
    private String dangQI;

    @Schema(description = "累计值")
    private String leiJi;

    @Schema(description = "同比")
    private String tongBi;

    @Schema(description = "环比")
    private String huanBi;

    @Schema(description = "预警字段值")
    private String warningFieldValue;

    @Schema(description = "预警字段值列表")
    private Object warningFieldValueList;
}