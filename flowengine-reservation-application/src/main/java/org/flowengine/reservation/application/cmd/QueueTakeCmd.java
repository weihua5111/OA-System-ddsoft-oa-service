package org.flowengine.reservation.application.cmd;

/**
 * 现场取号入参。
 * 20261007-chenweihua：P3-10。已预约者带 orderId 取号可插队优先；
 * 未预约者不带 orderId，由服务端代建草稿单（功能方案 §5.10）。
 *
 * @param orderId   订单主键，未预约现场取号时为空
 * @param serviceId 服务主键，未预约取号必填（用于代建草稿单）
 * @param queueType 队列类型
 * @param resourceId 资源主键，可空
 */
public record QueueTakeCmd(Long orderId, Long serviceId, String queueType, Long resourceId) {
}
