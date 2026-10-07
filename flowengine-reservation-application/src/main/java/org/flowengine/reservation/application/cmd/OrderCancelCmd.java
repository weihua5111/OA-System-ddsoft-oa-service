package org.flowengine.reservation.application.cmd;

import com.fasterxml.jackson.annotation.JsonAlias;

/**
 * 取消预约入参。
 * 20261007-chenweihua：cancelType 走字典 rsv_cancel_reason，reason 为补充说明。
 * 二者都保留而不是只留一个自由文本：字典项用于统计「取消原因分布」，
 * 自由文本用于客服复盘个案，合并成一项会让统计变成无法聚合的自然语言。
 *
 * <p>{@code @JsonAlias("id")}：手册 §1.4 冻结的入参名是 {@code id}，而域内统一叫 orderId。
 * 两个名字都收而不是二选一，是因为联调期一定有人按手册写 id、也有人按 VO 字段写 orderId，
 * 只认一个会让对方拿到「订单ID不能为空」这种与真实原因（字段名不一致）完全无关的报错。
 *
 * @param orderId    订单主键，兼容 id
 * @param cancelType 取消原因类型（计划变更/时间冲突/重复预约/其他）
 * @param reason     补充说明
 */
public record OrderCancelCmd(@JsonAlias("id") Long orderId, String cancelType, String reason) {
}
