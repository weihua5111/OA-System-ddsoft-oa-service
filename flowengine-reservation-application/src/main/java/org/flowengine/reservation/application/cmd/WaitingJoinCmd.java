package org.flowengine.reservation.application.cmd;

/**
 * 加入候补入参。
 * 20261007-chenweihua：P3-9。resourceId 可空——号源类服务不区分资源，
 * 只按时段排队；人员类服务则要指明「候补哪个医生的号」。
 *
 * @param slotId     时段主键
 * @param resourceId 资源主键，可空
 */
public record WaitingJoinCmd(Long slotId, Long resourceId) {
}
