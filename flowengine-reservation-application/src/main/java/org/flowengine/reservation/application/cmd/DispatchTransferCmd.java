package org.flowengine.reservation.application.cmd;

/**
 * 转派入参。
 * 20261007-chenweihua：转派 = 把当前受约人换掉并产生一条新的派单记录，
 * 原记录标记 transferred。与「拒单后重派」的区别在于发起方：
 * 转派由派单员主动发起，重派由受约人拒单触发，二者都要留痕但统计口径不同。
 *
 * @param orderId    订单主键
 * @param toUserId   新受约人用户主键
 * @param resourceId 新资源主键
 * @param reason     转派原因
 */
public record DispatchTransferCmd(Long orderId, Long toUserId, Long resourceId, String reason) {
}
