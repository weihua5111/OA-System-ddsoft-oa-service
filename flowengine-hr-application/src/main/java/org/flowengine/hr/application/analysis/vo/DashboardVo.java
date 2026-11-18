package org.flowengine.hr.application.analysis.vo;

import lombok.Data;
import org.flowengine.hr.application.analysis.support.DashboardRules;
import org.flowengine.hr.application.talent.support.TalentRules;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 驾驶舱聚合出参（B4-T1，GET /hr/dashboard）。
 * 20261117-chenweihua：卡片矩阵/结构/趋势/漏斗/分布/成本全部服务端聚合
 * （DashboardRules 冻结口径），前端后台态直接消费不再客户端聚合（B4-T2 接线）。
 * 成本掩码照前端 cardText/costOption 口径：无 SALARY_VIEW 时成本卡 value=null+text=****
 * （R49 量级不外泄），成本趋势逐月 cost=null（前端隐藏整图）；null 比率原样透传
 * （展示侧落「—」不臆造 0%）。deptScoped/managerDeptId 供口径说明展示
 * （本部门及子部门/全公司）。雪花 id 字符串出参防精度丢失。
 */
@Data
public class DashboardVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 基准日 yyyy-MM-dd（本地日历口径，页面生命周期定值由前端承接） */
    private String today;

    /** 基准月 yyyy-MM */
    private String month;

    /** 绩效基准季 yyyy-Qn */
    private String perfPeriod;

    /** 是否本部门子树口径（deptManager=true，hrAdmin=false） */
    private boolean deptScoped;

    /** 主管部门 id（全量口径 null；解析不到档案 null+空集不泄露） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long managerDeptId;

    /** 是否持 SALARY_VIEW（成本图可见性门，前端据此隐藏整图） */
    private boolean canSalary;

    /** 在职人数（试用+正式） */
    private int activeCount;

    /** 卡片矩阵（7 卡，含展示文本 text：null→—、成本无码→****） */
    private List<Card> cards = new ArrayList<>();

    /** 人数结构六维 */
    private DashboardRules.HeadcountStructure structure;

    /** 当月离职率（rate/left/avg） */
    private DashboardRules.TurnoverResult turnover;

    /** 编制使用率（used/total/rate/over） */
    private DashboardRules.UtilizationResult utilization;

    /** 考勤异常率（null=无考勤事实） */
    private BigDecimal anomalyRate;

    /** 培训覆盖（covered/rate/avgCredits） */
    private DashboardRules.TrainingCoverage training;

    /** 绩效等级分布（基准季） */
    private List<DashboardRules.GradeCount> perfDist = new ArrayList<>();

    /** 招聘漏斗（需求人数→候选人→面试→Offer→入职，相邻转化率） */
    private List<TalentRules.FunnelRate> funnel = new ArrayList<>();

    /** 人力成本趋势近 6 月（无 SALARY_VIEW 逐月 cost=null） */
    private List<DashboardRules.MonthCost> costTrend = new ArrayList<>();

    /** 入离职趋势近 6 月 */
    private List<DashboardRules.FlowPoint> flowTrend = new ArrayList<>();

    /** 合同证照到期预警数（现算+已处理事实按 id 合并，窗口定值 30 天） */
    private int alertCount;

    /** 卡片（DashboardCard + 服务端展示文本，cardText dashboard.vue L160-164 口径） */
    @Data
    public static class Card implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        private String key;
        private String label;
        /** 聚合值（null=零分母；成本无 SALARY_VIEW 时 null 防量级泄露） */
        private BigDecimal value;
        private String drillPath;
        /** 展示文本：null→「—」；成本无码→「****」；其余 String(value) */
        private String text;
    }
}
