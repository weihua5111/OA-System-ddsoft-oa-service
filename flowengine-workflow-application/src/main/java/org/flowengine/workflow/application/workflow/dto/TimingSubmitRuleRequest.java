package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;
import java.util.Map;

/**
 * 定时提交规则配置请求DTO
 * 用于保存流程模型的定时提交规则配置
 *
 * @author 陈伟华 Developer
 * @since 2026-07-14
 */
@Schema(description = "定时提交规则配置请求")
public class TimingSubmitRuleRequest {

    @Schema(description = "流程定义ID")
    @NotBlank(message = "流程定义ID不能为空")
    private String definitionId;

    /**
     * 流程定义版本号（2026-10-16 起必填）
     * 保存时按 (definitionId, procVersion) 定位唯一一条配置，编辑 V1 不会影响 V2..Vn。
     * 前端需在每次保存时带上当前编辑的版本号。
     */
    @Schema(description = "流程定义版本号(从1开始)", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "流程版本号不能为空")
    @Min(value = 1, message = "流程版本号必须大于等于1")
    private Integer procVersion;

    @Schema(description = "是否启用: 0-禁用, 1-启用")
    private Integer enabled;

    @Schema(description = "定时规则列表")
    private List<TimingRuleDTO> rules;

    @Schema(description = "步骤字段默认值列表")
    private List<StepDefaultDTO> stepDefaults;

    public TimingSubmitRuleRequest() {}

    public TimingSubmitRuleRequest(String definitionId, Integer procVersion, Integer enabled, List<TimingRuleDTO> rules, List<StepDefaultDTO> stepDefaults) {
        this.definitionId = definitionId;
        this.procVersion = procVersion;
        this.enabled = enabled;
        this.rules = rules;
        this.stepDefaults = stepDefaults;
    }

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

    @Schema(description = "定时规则")
    public static class TimingRuleDTO {
        @Schema(description = "规则ID(前端生成)")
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
