package org.flowengine.reservation.application.cmd;

import java.math.BigDecimal;
import java.util.List;

/**
 * 提交服务结果入参。
 * 20261007-chenweihua：P3-16。resultDetail 承载随服务类型变化的结构化结果
 * （配件清单/费用明细/巡检项点），故用 JSON 字符串而不是强类型字段——
 * 强类型意味着每加一类服务都要改 DTO 与表结构。
 *
 * @param orderId       订单主键
 * @param resultType    completed/partial/unsolved/transferred/delayed
 * @param resultSummary 结果摘要
 * @param resultDetail  结构化结果 JSON
 * @param costAmount    费用金额
 * @param attachments   附件
 */
public record ResultSubmitCmd(
    Long orderId,
    String resultType,
    String resultSummary,
    String resultDetail,
    BigDecimal costAmount,
    List<AttachmentCmd> attachments
) {
}
