package org.flowengine.reservation.application.cmd;

/**
 * 叫号入参。
 * 20261007-chenweihua：P3-10。windowId 记录在哪个窗口叫的，
 * 大屏与现场指引都靠它显示「请到 3 号窗口」。
 *
 * <p>用票号而不是主键定位：手册 §1.4 冻结的是 {@code ticketNo,windowId}，
 * 且窗口端拿到的是打印出来的票号——它可能来自另一个终端或纸质小票，
 * 那时手上只有票号，没有主键。
 *
 * @param ticketNo 票号
 * @param windowId 窗口主键
 */
public record QueueCallCmd(String ticketNo, Long windowId) {
}
