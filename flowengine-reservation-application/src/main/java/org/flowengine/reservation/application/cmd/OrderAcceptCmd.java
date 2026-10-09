package org.flowengine.reservation.application.cmd;

import com.fasterxml.jackson.annotation.JsonAlias;

/**
 * 受理入参（预约受理 / 受理驳回）。
 * 20261009-audit 补齐：状态机定义了 Action.ACCEPT/REJECT（验收清单 §4 第246/259行）
 * 但此前没有任何接口能触发"受理"，前端在 submitted 且无审批时会下发 accept/reject 动作，
 * 点击无落点——属「接口未实现」缺口，本期补上。
 *
 * <p>入参名沿用手册 §1.4 冻结的 {@code id}（兼容域内 orderId），
 * {@code accepted} true=受理 / false=驳回（驳回时 comment 必填）。
 *
 * @param orderId 订单主键，兼容 id
 * @param accepted true=受理，false=驳回
 * @param comment  受理意见，驳回时必填
 */
public record OrderAcceptCmd(@JsonAlias("id") Long orderId, Boolean accepted, String comment) {
}