package org.flowengine.reservation.application.cmd;

import com.fasterxml.jackson.annotation.JsonAlias;

/**
 * 内置轻量审批入参（功能方案 §5.7）。
 * 20261007-chenweihua：审批不接流程引擎，因此没有节点、没有会签，
 * 只有「通过 / 驳回 + 意见」。这样设计的原因是需要审批的服务（如用车、大额维修）
 * 只关心「谁批的、什么时候批的、意见是什么」，多级会签属于流程引擎的职责范围。
 *
 * @param orderId  订单主键，兼容手册 §1.4 的 id
 * @param approved true=通过，false=驳回
 * @param comment  审批意见，驳回时必填
 */
public record OrderApprovalCmd(@JsonAlias("id") Long orderId, Boolean approved, String comment) {
}
