package org.flowengine.crm.application.cmd;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 营销活动命令对象。
 * 20261026-chenweihua：只承载业务列，审计列由服务端维护，前端提交一律忽略。
 *
 * <p><b>status 不接受前端传值</b>：活动状态只能经状态流转接口变更，
 * 绕过状态机直接改状态会留下「预算已花但状态还是未开始」的活动，
 * 事后对账看不出这笔钱花在哪个阶段的投放上。
 */
@Data
public class CampaignCmd {

    /** 主键，修改时必填 */
    private Long id;

    /** 活动编号，留空由服务端按雪花 id 生成 */
    private String campaignNo;

    /** 活动名称 */
    private String campaignName;

    /** 活动类型 */
    private String campaignType;

    /** 活动开始时间 */
    private LocalDateTime startTime;

    /** 活动结束时间 */
    private LocalDateTime endTime;

    /** 活动状态（服务端忽略前端传值，只能经状态流转接口变更） */
    private String status;

    /** 活动预算 */
    private BigDecimal budget;

    /** 实际花费 */
    private BigDecimal actualCost;

    /** 目标触达人数 */
    private Integer targetCount;

    /** 实际触达人数 */
    private Integer actualCount;

    /** 活动内容 */
    private String content;

    /** 活动小结 */
    private String summary;

    /** 活动地址 */
    private String address;

    /** 预计收入 */
    private BigDecimal expectedIncome;

    /**
     * 实际收入。
     * 20261030-chenweihua：编辑表单里不出现这一列 —— 实际收入是「总结活动」时由负责人填的结论数据，
     * 允许编辑表单随手改，会让总结信息跟活动日志里的复盘对不上。
     */
    private BigDecimal actualIncome;

    /** 参与人员姓名，逗号分隔 */
    private String participants;

    /** 负责人 id */
    private Long ownerId;

    /** 负责人姓名 */
    private String ownerName;

    /** 归属部门 */
    private Long deptId;

    /** 备注 */
    private String remark;
}
