package org.flowengine.reservation.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 支付流水出参。
 * 20261007-chenweihua：原实现直接返回领域实体 {@code FeRsvOrderPay}，越过 VO 层。
 * 风险不在「多了几个字段」，而在于：实体的字段一旦增删（例如以后加内部对账批次号、
 * 加风控标记），对外契约会**静默改变**——前端与第三方都收不到任何提示。
 * 实体的职责是映射一张表，出参的职责是承诺一组字段，两者必须分开。
 *
 * <p>因此这里显式列出「详情页支付区块要展示什么」，并排除审计字段
 * （{@code delFlag} / {@code createBy} / {@code updateBy} / {@code updateTime}）——
 * 它们对调用方没有意义，泄漏出去只是把内部表结构暴露给外部。
 *
 * <p>ID 一律用 String：雪花 ID 超过 JS 的 {@code Number.MAX_SAFE_INTEGER}，
 * 回 Long 会在前端被静默截断成错误数字。
 */
@Data
@Schema(description = "支付流水")
public class OrderPayVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "流水主键")
    private String id;

    @Schema(description = "订单主键")
    private String orderId;

    @Schema(description = "订单号")
    private String orderNo;

    @Schema(description = "金额")
    private BigDecimal amount;

    @Schema(description = "方向：pay 收款 / refund 退费")
    private String direction;

    @Schema(description = "支付渠道")
    private String payChannel;

    @Schema(description = "渠道交易号")
    private String tradeNo;

    @Schema(description = "退费规则快照")
    private String refundRule;

    @Schema(description = "退费手续费")
    private BigDecimal refundFee;

    @Schema(description = "状态")
    private String status;

    @Schema(description = "操作人用户主键")
    private String operatorUserId;

    @Schema(description = "收款时间")
    private LocalDateTime paidTime;

    @Schema(description = "退费时间")
    private LocalDateTime refundTime;

    @Schema(description = "备注")
    private String remark;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;
}
