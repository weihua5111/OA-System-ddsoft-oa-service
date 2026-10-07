package org.flowengine.reservation.application.cmd;

/**
 * 抢单入参。
 * 20261007-chenweihua：只传 orderId，抢单人取自登录态。
 * 允许前端传「替别人抢」是危险的：抢单直接决定谁承接工作与后续绩效归属。
 *
 * @param orderId 订单主键
 */
public record GrabClaimCmd(Long orderId) {
}
