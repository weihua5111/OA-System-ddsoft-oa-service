package org.flowengine.crm.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.flowengine.crm.domain.support.CrmNumberSerializer;
import tools.jackson.databind.annotation.JsonSerialize;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 工作台概览出参。
 * 20261026-chenweihua：字段名与前端 src/types/api/crms.ts 的 CrmDashboardVO 逐字段对齐 ——
 * 统计卡片对不上是最难查的一类联调问题，字段名一旦漂移只能靠肉眼比对响应体才能发现。
 *
 * <p><b>数值字段逐个标 CrmNumberSerializer</b>：项目全局 Jackson 配置把所有 Number 输出成字符串
 * （存量模块的历史口径），而统计卡片要按金额排序，字符串排序会把 900 排到 1000 前面。
 *
 * <p><b>口径</b>：客户数 / 线索数 / 商机数 / 订单数 / 成交额 / 回款额 是部门（公司）级口径，
 * 不按归属人收敛（契约 §2.2「部门/公司级不收敛」，报表看的是整体）；
 * 待办任务数与待审批数是「我的」语义，只统计当前登录人名下的记录。
 */
@Data
@Schema(description = "工作台概览")
public class CrmDashboardVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 客户总数（未删除） */
    @Schema(description = "客户总数")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer customerCount;

    /** 线索总数（未删除） */
    @Schema(description = "线索总数")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer leadCount;

    /** 商机总数（未删除） */
    @Schema(description = "商机总数")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer opportunityCount;

    /** 订单总数（未删除） */
    @Schema(description = "订单总数")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer orderCount;

    /** 成交额：已通过审批的订单金额合计 */
    @Schema(description = "成交额")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal dealAmount;

    /** 回款额：已通过审批的回款单金额合计 */
    @Schema(description = "回款额")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal receivedAmount;

    /** 待办任务数：当前登录人名下未完成（未完成 / 进行中 / 未开始 / 已超时）的任务 */
    @Schema(description = "待办任务数")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer pendingTaskCount;

    /** 待审批数：当前登录人是当前审批人的审批中单据数 */
    @Schema(description = "待审批数")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer pendingApprovalCount;
}
