package org.flowengine.infrastructure.form.persistence;

import com.baomidou.mybatisplus.annotation.*;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 20260328-陈伟华-表单设计 PO（持久化对象）
 * 迁移自 jeespring-formdesign/FormDesign.java
 */
@TableName("form_design")
public class FormDesignPO implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "form_id", type = IdType.AUTO)
    private Integer formId;

    private String formName;

    private String formGroup;

    private String formGroupName;

    private String shelvesMarket;

    private String marketGroup;

    private String pricing;

    private String pricingTime;

    private Integer canTry;

    private Integer formVersion;

    private String industry;

    @TableField("\"type\"")
    private String type;

    private String preview;

    private String cover;

    private String introduce;

    private String recommend;

    private String boutique;

    private String selected;

    private String useMost;

    private String justIn;

    private Integer installnum;

    private String description;

    private String marketId;

    private String menuTypeId;

    private String menuId;

    private String createUserName;

    private String photo;

    private String dataPeriod;

    private String valueType;

    private String straight;

    private String oneField;

    private String oneUnit;

    private String warningField;

    private String warning;

    private String trend;

    private String statPeriod;

    private String compose;

    private Integer startSwitch;

    private Integer composeType;

    private String specifyData;

    private String relevance;

    private String personalAnalysis;

    private String deptAnalysis;

    private String composeUnit;

    private String label;

    private String lightWarningSetting;

    private String detailedDataFields;

    private String exportDetailedData;

    private String relatedProcess;

    private String userEfficiencyAnalysis;

    private String documentsAnalysis;

    private String oneFieldName;

    private Integer dashboardDataMax;

    private String riskWarning;

    private Long warningCycle;

    private Integer monthlyCumulative;

    private Integer annualCumulative;

    private String selectDeptList;

    private String deptName;

    private String userList;

    private String deptList;

    private String roleList;

    private String firstPrompt;

    private String warningPrompt;

    private String relatedPrompt;

    private String personPrompt;

    private String unitPrompt;

    private String trendPrompt;

    private String documentsPrompt;

    private String exportUserList;

    private String exportUserName;

    private Boolean ifFollowWithInterest;

    private String personResponsible;

    private String personResponsibleName;

    private String responsibleDepartment;

    private String responsibleDepartmentName;

    private Integer complianceValue;

    private String percentageComplianceValue;

    private String leiJi;

    @TableField("dang_qi")
    private String dangQI;

    private String tongBi;

    private String huanBi;

    private Boolean hasChild;

    private String onlinFromDisplayArea;

    private String onlinFromUpdateArea;

    private String onlinFromFixedColumnWidth;

    private Integer switchAll;

    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableLogic
    private Integer delFlag;

    private Integer status;

    private LocalDateTime publishTime;

    private String publishBy;

    private String publishByName;

    private String remark;

    public FormDesignPO() {}

    // Getters
    public Integer getFormId() { return formId; }
    public String getFormName() { return formName; }
    public String getFormGroup() { return formGroup; }
    public String getFormGroupName() { return formGroupName; }
    public String getShelvesMarket() { return shelvesMarket; }
    public String getMarketGroup() { return marketGroup; }
    public String getPricing() { return pricing; }
    public String getPricingTime() { return pricingTime; }
    public Integer getCanTry() { return canTry; }
    public Integer getFormVersion() { return formVersion; }
    public String getIndustry() { return industry; }
    public String getType() { return type; }
    public String getPreview() { return preview; }
    public String getCover() { return cover; }
    public String getIntroduce() { return introduce; }
    public String getRecommend() { return recommend; }
    public String getBoutique() { return boutique; }
    public String getSelected() { return selected; }
    public String getUseMost() { return useMost; }
    public String getJustIn() { return justIn; }
    public Integer getInstallnum() { return installnum; }
    public String getDescription() { return description; }
    public String getMarketId() { return marketId; }
    public String getMenuTypeId() { return menuTypeId; }
    public String getMenuId() { return menuId; }
    public String getCreateUserName() { return createUserName; }
    public String getPhoto() { return photo; }
    public String getDataPeriod() { return dataPeriod; }
    public String getValueType() { return valueType; }
    public String getStraight() { return straight; }
    public String getOneField() { return oneField; }
    public String getOneUnit() { return oneUnit; }
    public String getWarningField() { return warningField; }
    public String getWarning() { return warning; }
    public String getTrend() { return trend; }
    public String getStatPeriod() { return statPeriod; }
    public String getCompose() { return compose; }
    public Integer getStartSwitch() { return startSwitch; }
    public Integer getComposeType() { return composeType; }
    public String getSpecifyData() { return specifyData; }
    public String getRelevance() { return relevance; }
    public String getPersonalAnalysis() { return personalAnalysis; }
    public String getDeptAnalysis() { return deptAnalysis; }
    public String getComposeUnit() { return composeUnit; }
    public String getLabel() { return label; }
    public String getLightWarningSetting() { return lightWarningSetting; }
    public String getDetailedDataFields() { return detailedDataFields; }
    public String getExportDetailedData() { return exportDetailedData; }
    public String getRelatedProcess() { return relatedProcess; }
    public String getUserEfficiencyAnalysis() { return userEfficiencyAnalysis; }
    public String getDocumentsAnalysis() { return documentsAnalysis; }
    public String getOneFieldName() { return oneFieldName; }
    public Integer getDashboardDataMax() { return dashboardDataMax; }
    public String getRiskWarning() { return riskWarning; }
    public Long getWarningCycle() { return warningCycle; }
    public Integer getMonthlyCumulative() { return monthlyCumulative; }
    public Integer getAnnualCumulative() { return annualCumulative; }
    public String getSelectDeptList() { return selectDeptList; }
    public String getDeptName() { return deptName; }
    public String getUserList() { return userList; }
    public String getDeptList() { return deptList; }
    public String getRoleList() { return roleList; }
    public String getFirstPrompt() { return firstPrompt; }
    public String getWarningPrompt() { return warningPrompt; }
    public String getRelatedPrompt() { return relatedPrompt; }
    public String getPersonPrompt() { return personPrompt; }
    public String getUnitPrompt() { return unitPrompt; }
    public String getTrendPrompt() { return trendPrompt; }
    public String getDocumentsPrompt() { return documentsPrompt; }
    public String getExportUserList() { return exportUserList; }
    public String getExportUserName() { return exportUserName; }
    public Boolean getIfFollowWithInterest() { return ifFollowWithInterest; }
    public String getPersonResponsible() { return personResponsible; }
    public String getPersonResponsibleName() { return personResponsibleName; }
    public String getResponsibleDepartment() { return responsibleDepartment; }
    public String getResponsibleDepartmentName() { return responsibleDepartmentName; }
    public Integer getComplianceValue() { return complianceValue; }
    public String getPercentageComplianceValue() { return percentageComplianceValue; }
    public String getLeiJi() { return leiJi; }
    public String getDangQI() { return dangQI; }
    public String getTongBi() { return tongBi; }
    public String getHuanBi() { return huanBi; }
    public Boolean getHasChild() { return hasChild; }
    public String getOnlinFromDisplayArea() { return onlinFromDisplayArea; }
    public String getOnlinFromUpdateArea() { return onlinFromUpdateArea; }
    public String getOnlinFromFixedColumnWidth() { return onlinFromFixedColumnWidth; }
    public Integer getSwitchAll() { return switchAll; }
    public String getCreateBy() { return createBy; }
    public LocalDateTime getCreateTime() { return createTime; }
    public String getUpdateBy() { return updateBy; }
    public LocalDateTime getUpdateTime() { return updateTime; }
    public Integer getDelFlag() { return delFlag; }
    public Integer getStatus() { return status; }
    public LocalDateTime getPublishTime() { return publishTime; }
    public String getPublishBy() { return publishBy; }
    public String getPublishByName() { return publishByName; }
    public String getRemark() { return remark; }

    // Setters
    public void setFormId(Integer formId) { this.formId = formId; }
    public void setFormName(String formName) { this.formName = formName; }
    public void setFormGroup(String formGroup) { this.formGroup = formGroup; }
    public void setFormGroupName(String formGroupName) { this.formGroupName = formGroupName; }
    public void setShelvesMarket(String shelvesMarket) { this.shelvesMarket = shelvesMarket; }
    public void setMarketGroup(String marketGroup) { this.marketGroup = marketGroup; }
    public void setPricing(String pricing) { this.pricing = pricing; }
    public void setPricingTime(String pricingTime) { this.pricingTime = pricingTime; }
    public void setCanTry(Integer canTry) { this.canTry = canTry; }
    public void setFormVersion(Integer formVersion) { this.formVersion = formVersion; }
    public void setIndustry(String industry) { this.industry = industry; }
    public void setType(String type) { this.type = type; }
    public void setPreview(String preview) { this.preview = preview; }
    public void setCover(String cover) { this.cover = cover; }
    public void setIntroduce(String introduce) { this.introduce = introduce; }
    public void setRecommend(String recommend) { this.recommend = recommend; }
    public void setBoutique(String boutique) { this.boutique = boutique; }
    public void setSelected(String selected) { this.selected = selected; }
    public void setUseMost(String useMost) { this.useMost = useMost; }
    public void setJustIn(String justIn) { this.justIn = justIn; }
    public void setInstallnum(Integer installnum) { this.installnum = installnum; }
    public void setDescription(String description) { this.description = description; }
    public void setMarketId(String marketId) { this.marketId = marketId; }
    public void setMenuTypeId(String menuTypeId) { this.menuTypeId = menuTypeId; }
    public void setMenuId(String menuId) { this.menuId = menuId; }
    public void setCreateUserName(String createUserName) { this.createUserName = createUserName; }
    public void setPhoto(String photo) { this.photo = photo; }
    public void setDataPeriod(String dataPeriod) { this.dataPeriod = dataPeriod; }
    public void setValueType(String valueType) { this.valueType = valueType; }
    public void setStraight(String straight) { this.straight = straight; }
    public void setOneField(String oneField) { this.oneField = oneField; }
    public void setOneUnit(String oneUnit) { this.oneUnit = oneUnit; }
    public void setWarningField(String warningField) { this.warningField = warningField; }
    public void setWarning(String warning) { this.warning = warning; }
    public void setTrend(String trend) { this.trend = trend; }
    public void setStatPeriod(String statPeriod) { this.statPeriod = statPeriod; }
    public void setCompose(String compose) { this.compose = compose; }
    public void setStartSwitch(Integer startSwitch) { this.startSwitch = startSwitch; }
    public void setComposeType(Integer composeType) { this.composeType = composeType; }
    public void setSpecifyData(String specifyData) { this.specifyData = specifyData; }
    public void setRelevance(String relevance) { this.relevance = relevance; }
    public void setPersonalAnalysis(String personalAnalysis) { this.personalAnalysis = personalAnalysis; }
    public void setDeptAnalysis(String deptAnalysis) { this.deptAnalysis = deptAnalysis; }
    public void setComposeUnit(String composeUnit) { this.composeUnit = composeUnit; }
    public void setLabel(String label) { this.label = label; }
    public void setLightWarningSetting(String lightWarningSetting) { this.lightWarningSetting = lightWarningSetting; }
    public void setDetailedDataFields(String detailedDataFields) { this.detailedDataFields = detailedDataFields; }
    public void setExportDetailedData(String exportDetailedData) { this.exportDetailedData = exportDetailedData; }
    public void setRelatedProcess(String relatedProcess) { this.relatedProcess = relatedProcess; }
    public void setUserEfficiencyAnalysis(String userEfficiencyAnalysis) { this.userEfficiencyAnalysis = userEfficiencyAnalysis; }
    public void setDocumentsAnalysis(String documentsAnalysis) { this.documentsAnalysis = documentsAnalysis; }
    public void setOneFieldName(String oneFieldName) { this.oneFieldName = oneFieldName; }
    public void setDashboardDataMax(Integer dashboardDataMax) { this.dashboardDataMax = dashboardDataMax; }
    public void setRiskWarning(String riskWarning) { this.riskWarning = riskWarning; }
    public void setWarningCycle(Long warningCycle) { this.warningCycle = warningCycle; }
    public void setMonthlyCumulative(Integer monthlyCumulative) { this.monthlyCumulative = monthlyCumulative; }
    public void setAnnualCumulative(Integer annualCumulative) { this.annualCumulative = annualCumulative; }
    public void setSelectDeptList(String selectDeptList) { this.selectDeptList = selectDeptList; }
    public void setDeptName(String deptName) { this.deptName = deptName; }
    public void setUserList(String userList) { this.userList = userList; }
    public void setDeptList(String deptList) { this.deptList = deptList; }
    public void setRoleList(String roleList) { this.roleList = roleList; }
    public void setFirstPrompt(String firstPrompt) { this.firstPrompt = firstPrompt; }
    public void setWarningPrompt(String warningPrompt) { this.warningPrompt = warningPrompt; }
    public void setRelatedPrompt(String relatedPrompt) { this.relatedPrompt = relatedPrompt; }
    public void setPersonPrompt(String personPrompt) { this.personPrompt = personPrompt; }
    public void setUnitPrompt(String unitPrompt) { this.unitPrompt = unitPrompt; }
    public void setTrendPrompt(String trendPrompt) { this.trendPrompt = trendPrompt; }
    public void setDocumentsPrompt(String documentsPrompt) { this.documentsPrompt = documentsPrompt; }
    public void setExportUserList(String exportUserList) { this.exportUserList = exportUserList; }
    public void setExportUserName(String exportUserName) { this.exportUserName = exportUserName; }
    public void setIfFollowWithInterest(Boolean ifFollowWithInterest) { this.ifFollowWithInterest = ifFollowWithInterest; }
    public void setPersonResponsible(String personResponsible) { this.personResponsible = personResponsible; }
    public void setPersonResponsibleName(String personResponsibleName) { this.personResponsibleName = personResponsibleName; }
    public void setResponsibleDepartment(String responsibleDepartment) { this.responsibleDepartment = responsibleDepartment; }
    public void setResponsibleDepartmentName(String responsibleDepartmentName) { this.responsibleDepartmentName = responsibleDepartmentName; }
    public void setComplianceValue(Integer complianceValue) { this.complianceValue = complianceValue; }
    public void setPercentageComplianceValue(String percentageComplianceValue) { this.percentageComplianceValue = percentageComplianceValue; }
    public void setLeiJi(String leiJi) { this.leiJi = leiJi; }
    public void setDangQI(String dangQI) { this.dangQI = dangQI; }
    public void setTongBi(String tongBi) { this.tongBi = tongBi; }
    public void setHuanBi(String huanBi) { this.huanBi = huanBi; }
    public void setHasChild(Boolean hasChild) { this.hasChild = hasChild; }
    public void setOnlinFromDisplayArea(String onlinFromDisplayArea) { this.onlinFromDisplayArea = onlinFromDisplayArea; }
    public void setOnlinFromUpdateArea(String onlinFromUpdateArea) { this.onlinFromUpdateArea = onlinFromUpdateArea; }
    public void setOnlinFromFixedColumnWidth(String onlinFromFixedColumnWidth) { this.onlinFromFixedColumnWidth = onlinFromFixedColumnWidth; }
    public void setSwitchAll(Integer switchAll) { this.switchAll = switchAll; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
    public void setUpdateBy(String updateBy) { this.updateBy = updateBy; }
    public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }
    public void setDelFlag(Integer delFlag) { this.delFlag = delFlag; }
    public void setStatus(Integer status) { this.status = status; }
    public void setPublishTime(LocalDateTime publishTime) { this.publishTime = publishTime; }
    public void setPublishBy(String publishBy) { this.publishBy = publishBy; }
    public void setPublishByName(String publishByName) { this.publishByName = publishByName; }
    public void setRemark(String remark) { this.remark = remark; }
}