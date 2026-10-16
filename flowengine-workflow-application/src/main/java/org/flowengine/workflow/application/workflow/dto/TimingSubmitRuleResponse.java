package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 定时提交规则配置响应DTO
 * 用于返回流程模型的定时提交规则配置
 *
 * @author 陈伟华 Developer
 * @since 2026-07-14
 */
@Schema(description = "定时提交规则配置响应")
public class TimingSubmitRuleResponse {

    @Schema(description = "主键ID")
    private String id;

    @Schema(description = "流程定义ID")
    private String definitionId;

    @Schema(description = "流程定义版本号(本次读取的配置所属版本)")
    private Integer procVersion;

    @Schema(description = "是否启用: 0-禁用, 1-启用")
    private Integer enabled;

    @Schema(description = "定时规则列表")
    private List<TimingRuleDTO> rules;

    @Schema(description = "步骤字段默认值列表")
    private List<StepDefaultDTO> stepDefaults;

    @Schema(description = "创建者")
    private String createBy;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新者")
    private String updateBy;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;

    public TimingSubmitRuleResponse() {}

    public TimingSubmitRuleResponse(String id, String definitionId, Integer procVersion, Integer enabled, List<TimingRuleDTO> rules, List<StepDefaultDTO> stepDefaults, String createBy, LocalDateTime createTime, String updateBy, LocalDateTime updateTime) {
        this.id = id;
        this.definitionId = definitionId;
        this.procVersion = procVersion;
        this.enabled = enabled;
        this.rules = rules;
        this.stepDefaults = stepDefaults;
        this.createBy = createBy;
        this.createTime = createTime;
        this.updateBy = updateBy;
        this.updateTime = updateTime;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getDefinitionId() { return definitionId; }
    public void setDefinitionId(String definitionId) { this.definitionId = definitionId; }
    public Integer getProcVersion() { return procVersion; }
    public void setProcVersion(Integer procVersion) { this.procVersion = procVersion; }
    public Integer getEnabled() { return enabled; }
    public void setEnabled(Integer enabled) { this.enabled = enabled; }
    public List<TimingRuleDTO> getRules() { return rules; }
    public void setRules(List<TimingRuleDTO> rules) { this.rules = rules; }
    public List<StepDefaultDTO> getStepDefaults() { return stepDefaults; }
    public void setStepDefaults(List<StepDefaultDTO> stepDefaults) { this.stepDefaults = stepDefaults; }
    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }
    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
    public String getUpdateBy() { return updateBy; }
    public void setUpdateBy(String updateBy) { this.updateBy = updateBy; }
    public LocalDateTime getUpdateTime() { return updateTime; }
    public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }

    @Schema(description = "定时规则")
    public static class TimingRuleDTO {
        @Schema(description = "规则ID")
        private String id;

        @Schema(description = "定时类型: daily-每天, weekly-每周, monthly-每月, yearly-每年, monthlyWeek-每月第N周")
        private String timingType;

        @Schema(description = "小时(0-23)")
        private Integer hour;

        @Schema(description = "分钟(0-59)")
        private Integer minute;

        @Schema(description = "星期几(每周模式): 0=周日, 1=周一, ..., 6=周六")
        private List<Integer> weekDays;

        @Schema(description = "日期(每月模式): 1-31")
        private List<Integer> monthDays;

        @Schema(description = "月份(每年模式): 1-12")
        private List<Integer> months;

        @Schema(description = "日期(每年模式): 1-31")
        private List<Integer> yearlyDays;

        @Schema(description = "第几周(每月第N周模式): 1,2,3,4,5")
        private List<Integer> weekNumbers;

        @Schema(description = "星期几(每月第N周模式): 0=周日, 1=周一, ..., 6=周六")
        private List<Integer> monthlyWeekDays;

        public TimingRuleDTO() {}

        public String getId() { return id; }
        public void setId(String id) { this.id = id; }
        public String getTimingType() { return timingType; }
        public void setTimingType(String timingType) { this.timingType = timingType; }
        public Integer getHour() { return hour; }
        public void setHour(Integer hour) { this.hour = hour; }
        public Integer getMinute() { return minute; }
        public void setMinute(Integer minute) { this.minute = minute; }
        public List<Integer> getWeekDays() { return weekDays; }
        public void setWeekDays(List<Integer> weekDays) { this.weekDays = weekDays; }
        public List<Integer> getMonthDays() { return monthDays; }
        public void setMonthDays(List<Integer> monthDays) { this.monthDays = monthDays; }
        public List<Integer> getMonths() { return months; }
        public void setMonths(List<Integer> months) { this.months = months; }
        public List<Integer> getYearlyDays() { return yearlyDays; }
        public void setYearlyDays(List<Integer> yearlyDays) { this.yearlyDays = yearlyDays; }
        public List<Integer> getWeekNumbers() { return weekNumbers; }
        public void setWeekNumbers(List<Integer> weekNumbers) { this.weekNumbers = weekNumbers; }
        public List<Integer> getMonthlyWeekDays() { return monthlyWeekDays; }
        public void setMonthlyWeekDays(List<Integer> monthlyWeekDays) { this.monthlyWeekDays = monthlyWeekDays; }
    }

    @Schema(description = "步骤默认值")
    public static class StepDefaultDTO {
        @Schema(description = "步骤Key")
        private String stepKey;

        @Schema(description = "步骤名称")
        private String stepName;

        @Schema(description = "字段默认值Map")
        private Map<String, Object> fields;

        public StepDefaultDTO() {}

        public StepDefaultDTO(String stepKey, String stepName, Map<String, Object> fields) {
            this.stepKey = stepKey;
            this.stepName = stepName;
            this.fields = fields;
        }

        public String getStepKey() { return stepKey; }
        public void setStepKey(String stepKey) { this.stepKey = stepKey; }
        public String getStepName() { return stepName; }
        public void setStepName(String stepName) { this.stepName = stepName; }
        public Map<String, Object> getFields() { return fields; }
        public void setFields(Map<String, Object> fields) { this.fields = fields; }
    }
}
