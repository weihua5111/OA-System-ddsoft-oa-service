package org.flowengine.application.form.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

import java.io.Serializable;

/**
 * 20260328-陈伟华-表单设计保存 DTO
 *
 * @author 陈伟华
 */
@Schema(description = "表单设计保存")
public class FormDesignSaveDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "表单ID（更新时传入）")
    private Integer formId;

    @NotBlank(message = "表单名称不能为空")
    @Schema(description = "表单名称")
    private String formName;

    @Schema(description = "内部分类")
    private String formGroup;

    @Schema(description = "表单描述")
    private String description;

    @Schema(description = "行业")
    private String industry;

    @Schema(description = "类型")
    private String type;

    @Schema(description = "上架市场")
    private String shelvesMarket;

    @Schema(description = "市场分类")
    private String marketGroup;

    @Schema(description = "定价")
    private String pricing;

    @Schema(description = "定价时间")
    private String pricingTime;

    @Schema(description = "可试用天数")
    private Integer canTry;

    @Schema(description = "封面图")
    private String cover;

    @Schema(description = "预览图")
    private String preview;

    @Schema(description = "说明介绍")
    private String introduce;

    @Schema(description = "推荐")
    private String recommend;

    @Schema(description = "精品")
    private String boutique;

    @Schema(description = "精选")
    private String selected;

    @Schema(description = "常用")
    private String useMost;

    @Schema(description = "即时")
    private String justIn;

    @Schema(description = "表单版本")
    private Integer formVersion;

    @Schema(description = "在线展示区域")
    private String onlinFromDisplayArea;

    @Schema(description = "在线更新区域")
    private String onlinFromUpdateArea;

    @Schema(description = "在线固定列宽")
    private String onlinFromFixedColumnWidth;

    @Schema(description = "菜单类型ID")
    private String menuTypeId;

    @Schema(description = "菜单ID")
    private String menuId;

    @Schema(description = "数据周期")
    private String dataPeriod;

    @Schema(description = "值类型")
    private String valueType;

    @Schema(description = "正反向")
    private String straight;

    @Schema(description = "第一字段")
    private String oneField;

    @Schema(description = "第一单位")
    private String oneUnit;

    @Schema(description = "预警字段")
    private String warningField;

    @Schema(description = "变化趋势")
    private String trend;

    @Schema(description = "统计周期")
    private String statPeriod;

    @Schema(description = "组成分析")
    private String compose;

    @Schema(description = "启动开关")
    private Integer startSwitch;

    @Schema(description = "组成分析类型")
    private Integer composeType;

    @Schema(description = "关联指标")
    private String relevance;

    @Schema(description = "个人分析")
    private String personalAnalysis;

    @Schema(description = "部门分析")
    private String deptAnalysis;

    // 显式 getter/setter（解决 Lombok 在 JDK25 下可能的兼容性问题）
    public Integer getFormId() { return formId; }
    public void setFormId(Integer formId) { this.formId = formId; }
    public String getFormName() { return formName; }
    public void setFormName(String formName) { this.formName = formName; }
    public String getFormGroup() { return formGroup; }
    public void setFormGroup(String formGroup) { this.formGroup = formGroup; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getIndustry() { return industry; }
    public void setIndustry(String industry) { this.industry = industry; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getShelvesMarket() { return shelvesMarket; }
    public void setShelvesMarket(String shelvesMarket) { this.shelvesMarket = shelvesMarket; }
    public String getMarketGroup() { return marketGroup; }
    public void setMarketGroup(String marketGroup) { this.marketGroup = marketGroup; }
    public String getPricing() { return pricing; }
    public void setPricing(String pricing) { this.pricing = pricing; }
    public String getPricingTime() { return pricingTime; }
    public void setPricingTime(String pricingTime) { this.pricingTime = pricingTime; }
    public Integer getCanTry() { return canTry; }
    public void setCanTry(Integer canTry) { this.canTry = canTry; }
    public String getCover() { return cover; }
    public void setCover(String cover) { this.cover = cover; }
    public String getPreview() { return preview; }
    public void setPreview(String preview) { this.preview = preview; }
    public String getIntroduce() { return introduce; }
    public void setIntroduce(String introduce) { this.introduce = introduce; }
    public String getRecommend() { return recommend; }
    public void setRecommend(String recommend) { this.recommend = recommend; }
    public String getBoutique() { return boutique; }
    public void setBoutique(String boutique) { this.boutique = boutique; }
    public String getSelected() { return selected; }
    public void setSelected(String selected) { this.selected = selected; }
    public String getUseMost() { return useMost; }
    public void setUseMost(String useMost) { this.useMost = useMost; }
    public String getJustIn() { return justIn; }
    public void setJustIn(String justIn) { this.justIn = justIn; }
    public Integer getFormVersion() { return formVersion; }
    public void setFormVersion(Integer formVersion) { this.formVersion = formVersion; }
    public String getOnlinFromDisplayArea() { return onlinFromDisplayArea; }
    public void setOnlinFromDisplayArea(String onlinFromDisplayArea) { this.onlinFromDisplayArea = onlinFromDisplayArea; }
    public String getOnlinFromUpdateArea() { return onlinFromUpdateArea; }
    public void setOnlinFromUpdateArea(String onlinFromUpdateArea) { this.onlinFromUpdateArea = onlinFromUpdateArea; }
    public String getOnlinFromFixedColumnWidth() { return onlinFromFixedColumnWidth; }
    public void setOnlinFromFixedColumnWidth(String onlinFromFixedColumnWidth) { this.onlinFromFixedColumnWidth = onlinFromFixedColumnWidth; }
    public String getMenuTypeId() { return menuTypeId; }
    public void setMenuTypeId(String menuTypeId) { this.menuTypeId = menuTypeId; }
    public String getMenuId() { return menuId; }
    public void setMenuId(String menuId) { this.menuId = menuId; }
    public String getDataPeriod() { return dataPeriod; }
    public void setDataPeriod(String dataPeriod) { this.dataPeriod = dataPeriod; }
    public String getValueType() { return valueType; }
    public void setValueType(String valueType) { this.valueType = valueType; }
    public String getStraight() { return straight; }
    public void setStraight(String straight) { this.straight = straight; }
    public String getOneField() { return oneField; }
    public void setOneField(String oneField) { this.oneField = oneField; }
    public String getOneUnit() { return oneUnit; }
    public void setOneUnit(String oneUnit) { this.oneUnit = oneUnit; }
    public String getWarningField() { return warningField; }
    public void setWarningField(String warningField) { this.warningField = warningField; }
    public String getTrend() { return trend; }
    public void setTrend(String trend) { this.trend = trend; }
    public String getStatPeriod() { return statPeriod; }
    public void setStatPeriod(String statPeriod) { this.statPeriod = statPeriod; }
    public String getCompose() { return compose; }
    public void setCompose(String compose) { this.compose = compose; }
    public Integer getStartSwitch() { return startSwitch; }
    public void setStartSwitch(Integer startSwitch) { this.startSwitch = startSwitch; }
    public Integer getComposeType() { return composeType; }
    public void setComposeType(Integer composeType) { this.composeType = composeType; }
    public String getRelevance() { return relevance; }
    public void setRelevance(String relevance) { this.relevance = relevance; }
    public String getPersonalAnalysis() { return personalAnalysis; }
    public void setPersonalAnalysis(String personalAnalysis) { this.personalAnalysis = personalAnalysis; }
    public String getDeptAnalysis() { return deptAnalysis; }
    public void setDeptAnalysis(String deptAnalysis) { this.deptAnalysis = deptAnalysis; }
}