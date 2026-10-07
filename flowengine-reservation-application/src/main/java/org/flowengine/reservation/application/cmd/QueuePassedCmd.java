package org.flowengine.reservation.application.cmd;

/**
 * 过号处理入参。
 * 20261007-chenweihua：P3-10。passedPolicy 允许现场临时覆盖服务配置的默认策略
 * （政务大厅高峰时管理员可能把「重排末位」临时改成「作废」以清空队列），
 * 故不强制取配置值，但覆盖动作会写进轨迹留痕。
 *
 * <p>按票号定位，理由同 {@link QueueCallCmd}。
 *
 * @param ticketNo     票号
 * @param passedPolicy requeue 重排末位 / void 作废 / reschedule 改约
 */
public record QueuePassedCmd(String ticketNo, String passedPolicy) {
}
