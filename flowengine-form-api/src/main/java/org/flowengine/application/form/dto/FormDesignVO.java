package org.flowengine.application.form.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.io.Serializable;

/**
 * 20260328-陈伟华-表单设计 VO（视图对象）
 *
 * @author 陈伟华
 */
@Schema(description = "表单设计")
public class FormDesignVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "表单ID")
    private Integer formId;

    @Schema(description = "表单名称")
    private String formName;

    @Schema(description = "内部分类")
    private String formGroup;

    @Schema(description = "内部分类名称")
    private String formGroupName;

    @Schema(description = "表单版本号")
    private Integer formVersion;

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

    @Schema(description = "可试用天数")
    private Integer canTry;

    @Schema(description = "封面图")
    private String cover;

    @Schema(description = "预览图")
    private String preview;

    @Schema(description = "说明介绍")
    private String introduce;

    @Schema(description = "小编推荐")
    private String recommend;

    @Schema(description = "精品表单")
    private String boutique;

    @Schema(description = "行业精选")
    private String selected;

    @Schema(description = "使用最多")
    private String useMost;

    @Schema(description = "最新上架")
    private String justIn;

    @Schema(description = "安装次数")
    private Integer installnum;

    @Schema(description = "创建用户名称")
    private String createUserName;

    @Schema(description = "创建用户头像")
    private String photo;

    @Schema(description = "创建时间")
    private String createTime;

    @Schema(description = "更新时间")
    private String updateTime;

    @Schema(description = "菜单类型ID")
    private String menuTypeId;

    @Schema(description = "菜单ID")
    private String menuId;

    @Schema(description = "数据周期")
    private String dataPeriod;

    @Schema(description = "值类型")
    private String valueType;

    @Schema(description = "启动开关")
    private Integer startSwitch;

    @Schema(description = "预警字段")
    private String warningField;

    @Schema(description = "变化趋势")
    private String trend;

    @Schema(description = "统计周期")
    private String statPeriod;

    @Schema(description = "组成分析")
    private String compose;

    @Schema(description = "关联指标")
    private String relevance;

    @Schema(description = "个人分析")
    private String personalAnalysis;

    @Schema(description = "部门分析")
    private String deptAnalysis;

    @Schema(description = "责任人")
    private String personResponsible;

    @Schema(description = "责任部门")
    private String responsibleDepartment;

    @Schema(description = "达标值")
    private Integer complianceValue;

    @Schema(description = "表单状态：0-草稿, 1-待发布, 2-已发布, 3-已下线")
    private Integer status;

    @Schema(description = "状态描述")
    private String statusDesc;

    @Schema(description = "发布时间")
    private String publishTime;

    @Schema(description = "发布人ID")
    private String publishBy;

    @Schema(description = "发布人名称")
    private String publishByName;

    public FormDesignVO() {}

    // Getter/Setter
    public Integer getFormId() { return formId; }
    public void setFormId(Integer formId) { this.formId = formId; }

    public String getFormName() { return formName; }
    public void setFormName(String formName) { this.formName = formName; }

    public String getFormGroup() { return formGroup; }
    public void setFormGroup(String formGroup) { this.formGroup = formGroup; }

    public String getFormGroupName() { return formGroupName; }
    public void setFormGroupName(String formGroupName) { this.formGroupName = formGroupName; }

    public Integer getFormVersion() { return formVersion; }
    public void setFormVersion(Integer formVersion) { this.formVersion = formVersion; }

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

    public Integer getInstallnum() { return installnum; }
    public void setInstallnum(Integer installnum) { this.installnum = installnum; }

    public String getCreateUserName() { return createUserName; }
    public void setCreateUserName(String createUserName) { this.createUserName = createUserName; }

    public String getPhoto() { return photo; }
    public void setPhoto(String photo) { this.photo = photo; }

    public String getCreateTime() { return createTime; }
    public void setCreateTime(String createTime) { this.createTime = createTime; }

    public String getUpdateTime() { return updateTime; }
    public void setUpdateTime(String updateTime) { this.updateTime = updateTime; }

    public String getMenuTypeId() { return menuTypeId; }
    public void setMenuTypeId(String menuTypeId) { this.menuTypeId = menuTypeId; }

    public String getMenuId() { return menuId; }
    public void setMenuId(String menuId) { this.menuId = menuId; }

    public String getDataPeriod() { return dataPeriod; }
    public void setDataPeriod(String dataPeriod) { this.dataPeriod = dataPeriod; }

    public String getValueType() { return valueType; }
    public void setValueType(String valueType) { this.valueType = valueType; }

    public Integer getStartSwitch() { return startSwitch; }
    public void setStartSwitch(Integer startSwitch) { this.startSwitch = startSwitch; }

    public String getWarningField() { return warningField; }
    public void setWarningField(String warningField) { this.warningField = warningField; }

    public String getTrend() { return trend; }
    public void setTrend(String trend) { this.trend = trend; }

    public String getStatPeriod() { return statPeriod; }
    public void setStatPeriod(String statPeriod) { this.statPeriod = statPeriod; }

    public String getCompose() { return compose; }
    public void setCompose(String compose) { this.compose = compose; }

    public String getRelevance() { return relevance; }
    public void setRelevance(String relevance) { this.relevance = relevance; }

    public String getPersonalAnalysis() { return personalAnalysis; }
    public void setPersonalAnalysis(String personalAnalysis) { this.personalAnalysis = personalAnalysis; }

    public String getDeptAnalysis() { return deptAnalysis; }
    public void setDeptAnalysis(String deptAnalysis) { this.deptAnalysis = deptAnalysis; }

    public String getPersonResponsible() { return personResponsible; }
    public void setPersonResponsible(String personResponsible) { this.personResponsible = personResponsible; }

    public String getResponsibleDepartment() { return responsibleDepartment; }
    public void setResponsibleDepartment(String responsibleDepartment) { this.responsibleDepartment = responsibleDepartment; }

    public Integer getComplianceValue() { return complianceValue; }
    public void setComplianceValue(Integer complianceValue) { this.complianceValue = complianceValue; }

    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }

    public String getStatusDesc() { return statusDesc; }
    public void setStatusDesc(String statusDesc) { this.statusDesc = statusDesc; }

    public String getPublishTime() { return publishTime; }
    public void setPublishTime(String publishTime) { this.publishTime = publishTime; }

    public String getPublishBy() { return publishBy; }
    public void setPublishBy(String publishBy) { this.publishBy = publishBy; }

    public String getPublishByName() { return publishByName; }
    public void setPublishByName(String publishByName) { this.publishByName = publishByName; }

    // Builder
    public static FormDesignVOBuilder builder() {
        return new FormDesignVOBuilder();
    }

    public static class FormDesignVOBuilder {
        private Integer formId;
        private String formName;
        private String formGroup;
        private String formGroupName;
        private Integer formVersion;
        private String description;
        private String industry;
        private String type;
        private String shelvesMarket;
        private String marketGroup;
        private String pricing;
        private Integer canTry;
        private String cover;
        private String preview;
        private String introduce;
        private String recommend;
        private String boutique;
        private String selected;
        private String useMost;
        private String justIn;
        private Integer installnum;
        private String createUserName;
        private String photo;
        private String createTime;
        private String updateTime;
        private String menuTypeId;
        private String menuId;
        private String dataPeriod;
        private String valueType;
        private Integer startSwitch;
        private String warningField;
        private String trend;
        private String statPeriod;
        private String compose;
        private String relevance;
        private String personalAnalysis;
        private String deptAnalysis;
        private String personResponsible;
        private String responsibleDepartment;
        private Integer complianceValue;
        private Integer status;
        private String statusDesc;
        private String publishTime;
        private String publishBy;
        private String publishByName;

        public FormDesignVOBuilder formId(Integer formId) { this.formId = formId; return this; }
        public FormDesignVOBuilder formName(String formName) { this.formName = formName; return this; }
        public FormDesignVOBuilder formGroup(String formGroup) { this.formGroup = formGroup; return this; }
        public FormDesignVOBuilder formGroupName(String formGroupName) { this.formGroupName = formGroupName; return this; }
        public FormDesignVOBuilder formVersion(Integer formVersion) { this.formVersion = formVersion; return this; }
        public FormDesignVOBuilder description(String description) { this.description = description; return this; }
        public FormDesignVOBuilder industry(String industry) { this.industry = industry; return this; }
        public FormDesignVOBuilder type(String type) { this.type = type; return this; }
        public FormDesignVOBuilder shelvesMarket(String shelvesMarket) { this.shelvesMarket = shelvesMarket; return this; }
        public FormDesignVOBuilder marketGroup(String marketGroup) { this.marketGroup = marketGroup; return this; }
        public FormDesignVOBuilder pricing(String pricing) { this.pricing = pricing; return this; }
        public FormDesignVOBuilder canTry(Integer canTry) { this.canTry = canTry; return this; }
        public FormDesignVOBuilder cover(String cover) { this.cover = cover; return this; }
        public FormDesignVOBuilder preview(String preview) { this.preview = preview; return this; }
        public FormDesignVOBuilder introduce(String introduce) { this.introduce = introduce; return this; }
        public FormDesignVOBuilder recommend(String recommend) { this.recommend = recommend; return this; }
        public FormDesignVOBuilder boutique(String boutique) { this.boutique = boutique; return this; }
        public FormDesignVOBuilder selected(String selected) { this.selected = selected; return this; }
        public FormDesignVOBuilder useMost(String useMost) { this.useMost = useMost; return this; }
        public FormDesignVOBuilder justIn(String justIn) { this.justIn = justIn; return this; }
        public FormDesignVOBuilder installnum(Integer installnum) { this.installnum = installnum; return this; }
        public FormDesignVOBuilder createUserName(String createUserName) { this.createUserName = createUserName; return this; }
        public FormDesignVOBuilder photo(String photo) { this.photo = photo; return this; }
        public FormDesignVOBuilder createTime(String createTime) { this.createTime = createTime; return this; }
        public FormDesignVOBuilder updateTime(String updateTime) { this.updateTime = updateTime; return this; }
        public FormDesignVOBuilder menuTypeId(String menuTypeId) { this.menuTypeId = menuTypeId; return this; }
        public FormDesignVOBuilder menuId(String menuId) { this.menuId = menuId; return this; }
        public FormDesignVOBuilder dataPeriod(String dataPeriod) { this.dataPeriod = dataPeriod; return this; }
        public FormDesignVOBuilder valueType(String valueType) { this.valueType = valueType; return this; }
        public FormDesignVOBuilder startSwitch(Integer startSwitch) { this.startSwitch = startSwitch; return this; }
        public FormDesignVOBuilder warningField(String warningField) { this.warningField = warningField; return this; }
        public FormDesignVOBuilder trend(String trend) { this.trend = trend; return this; }
        public FormDesignVOBuilder statPeriod(String statPeriod) { this.statPeriod = statPeriod; return this; }
        public FormDesignVOBuilder compose(String compose) { this.compose = compose; return this; }
        public FormDesignVOBuilder relevance(String relevance) { this.relevance = relevance; return this; }
        public FormDesignVOBuilder personalAnalysis(String personalAnalysis) { this.personalAnalysis = personalAnalysis; return this; }
        public FormDesignVOBuilder deptAnalysis(String deptAnalysis) { this.deptAnalysis = deptAnalysis; return this; }
        public FormDesignVOBuilder personResponsible(String personResponsible) { this.personResponsible = personResponsible; return this; }
        public FormDesignVOBuilder responsibleDepartment(String responsibleDepartment) { this.responsibleDepartment = responsibleDepartment; return this; }
        public FormDesignVOBuilder complianceValue(Integer complianceValue) { this.complianceValue = complianceValue; return this; }
        public FormDesignVOBuilder status(Integer status) { this.status = status; return this; }
        public FormDesignVOBuilder statusDesc(String statusDesc) { this.statusDesc = statusDesc; return this; }
        public FormDesignVOBuilder publishTime(String publishTime) { this.publishTime = publishTime; return this; }
        public FormDesignVOBuilder publishBy(String publishBy) { this.publishBy = publishBy; return this; }
        public FormDesignVOBuilder publishByName(String publishByName) { this.publishByName = publishByName; return this; }

        public FormDesignVO build() {
            FormDesignVO vo = new FormDesignVO();
            vo.setFormId(this.formId);
            vo.setFormName(this.formName);
            vo.setFormGroup(this.formGroup);
            vo.setFormGroupName(this.formGroupName);
            vo.setFormVersion(this.formVersion);
            vo.setDescription(this.description);
            vo.setIndustry(this.industry);
            vo.setType(this.type);
            vo.setShelvesMarket(this.shelvesMarket);
            vo.setMarketGroup(this.marketGroup);
            vo.setPricing(this.pricing);
            vo.setCanTry(this.canTry);
            vo.setCover(this.cover);
            vo.setPreview(this.preview);
            vo.setIntroduce(this.introduce);
            vo.setRecommend(this.recommend);
            vo.setBoutique(this.boutique);
            vo.setSelected(this.selected);
            vo.setUseMost(this.useMost);
            vo.setJustIn(this.justIn);
            vo.setInstallnum(this.installnum);
            vo.setCreateUserName(this.createUserName);
            vo.setPhoto(this.photo);
            vo.setCreateTime(this.createTime);
            vo.setUpdateTime(this.updateTime);
            vo.setMenuTypeId(this.menuTypeId);
            vo.setMenuId(this.menuId);
            vo.setDataPeriod(this.dataPeriod);
            vo.setValueType(this.valueType);
            vo.setStartSwitch(this.startSwitch);
            vo.setWarningField(this.warningField);
            vo.setTrend(this.trend);
            vo.setStatPeriod(this.statPeriod);
            vo.setCompose(this.compose);
            vo.setRelevance(this.relevance);
            vo.setPersonalAnalysis(this.personalAnalysis);
            vo.setDeptAnalysis(this.deptAnalysis);
            vo.setPersonResponsible(this.personResponsible);
            vo.setResponsibleDepartment(this.responsibleDepartment);
            vo.setComplianceValue(this.complianceValue);
            vo.setStatus(this.status);
            vo.setStatusDesc(this.statusDesc);
            vo.setPublishTime(this.publishTime);
            vo.setPublishBy(this.publishBy);
            vo.setPublishByName(this.publishByName);
            return vo;
        }
    }
}