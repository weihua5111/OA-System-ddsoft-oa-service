package org.flowengine.reservation.application.cmd;

/**
 * 申请人确认服务结果入参。
 * 20261007-chenweihua：P3-17。驳回必填原因——结果驳回会触发返工，
 * 没有原因的驳回让受约人无从下手，只能反复追问。
 *
 * @param orderId      订单主键
 * @param accepted     true=确认，false=驳回
 * @param rejectReason 驳回原因
 */
public record ResultConfirmCmd(Long orderId, Boolean accepted, String rejectReason) {
}
