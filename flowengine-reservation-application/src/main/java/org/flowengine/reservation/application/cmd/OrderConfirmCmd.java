package org.flowengine.reservation.application.cmd;

import com.fasterxml.jackson.annotation.JsonAlias;

import java.time.LocalDateTime;

/**
 * 确认/驳回入参（受约人确认、申请人确认、结果确认三处共用）。
 * 20261007-chenweihua：受约人确认时允许同时改时间与改人（host_can_modify 控制），
 * 所以带上 newStartTime/newResourceId；申请人确认与结果确认不会用到这两个字段。
 * 共用一条入参而不是三条，是因为三处的差异只在「哪些字段生效」，
 * 而这个判断在应用层按 confirmType 做一次即可，拆三条入参会让前端也要记三套字段。
 *
 * <p>{@code confirmType} 可空：手册 §1.4 的入参只有 {@code id}，说明它期望服务端
 * 自己判断这一步在确认什么。应用层在 confirmType 为空时按当前状态推断，
 * 既不违背冻结签名，也让前端少传一个必然能从状态推出的字段。
 *
 * @param orderId      订单主键，兼容 id
 * @param confirmType  provider 受约人确认 / applicant 申请人确认 / result 结果确认，可空自动推断
 * @param accepted     true=同意，false=驳回
 * @param opinion      意见或驳回原因
 * @param newStartTime 受约人改期时的新开始时间，可空
 * @param newResourceId 受约人改派时的新资源，可空
 */
public record OrderConfirmCmd(
    @JsonAlias("id") Long orderId,
    String confirmType,
    Boolean accepted,
    String opinion,
    LocalDateTime newStartTime,
    Long newResourceId
) {
}
