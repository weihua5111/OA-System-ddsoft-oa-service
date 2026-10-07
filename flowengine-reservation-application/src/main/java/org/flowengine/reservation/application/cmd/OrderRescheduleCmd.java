package org.flowengine.reservation.application.cmd;

import com.fasterxml.jackson.annotation.JsonAlias;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 改约入参。
 * 20261007-chenweihua：changedFields 由调用方显式声明本次改了哪些维度，
 * 服务端据此对照 reschedule_fields 白名单放行。不靠「新旧值比对自动推断」——
 * 前端回传的时间可能带毫秒精度差异，自动推断会把「没改时间」判成改了时间，
 * 从而错误地拦下本该放行的改约。
 *
 * <p>字段名与手册 §1.4 对齐（id / changeFields / newResourceId）；
 * orderId 同时接受 id、changedFields 同时接受 changeFields，理由见 {@link OrderCancelCmd}。
 *
 * @param orderId       订单主键，兼容 id
 * @param newSlotId     新时段主键，可空表示不改时段
 * @param newResourceId 新受约资源，可空表示不改资源
 * @param newStartTime  新开始时间，可空
 * @param newEndTime    新结束时间，可空
 * @param changedFields 本次改动的维度集合 time/resource/content/quantity
 * @param reason        改约原因
 */
public record OrderRescheduleCmd(
    @JsonAlias("id") Long orderId,
    Long newSlotId,
    Long newResourceId,
    LocalDateTime newStartTime,
    LocalDateTime newEndTime,
    @JsonAlias("changeFields") List<String> changedFields,
    String reason
) {
}
