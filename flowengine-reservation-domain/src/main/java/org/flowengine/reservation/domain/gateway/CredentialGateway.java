package org.flowengine.reservation.domain.gateway;

/**
 * 数字凭证端口（运行域 → 凭证子域）。
 * 20261007-chenweihua：凭证的签发、撤销、重签由 P5（A5）实现，运行域只在状态流转的
 * 关键节点调用，不碰 fe_rsv_credential 的字段。
 *
 * <p><b>三个动作对应的业务时机</b>：
 * <ul>
 *   <li>issue —— 预约成立（confirmed）且 autoIssueCredential 打开时；</li>
 *   <li>revoke —— 取消、驳回、爽约时，旧码必须立刻失效，否则「取消了还能开门」；</li>
 *   <li>reissue —— 改约改时间、受约人改期改人后，原码的有效期与新时间不匹配，必须换码。</li>
 * </ul>
 *
 * <p>运行域不做凭证的状态判断：扫码能不能进由核验端问 A5，避免同一套规则在两处各写一遍。
 */
public interface CredentialGateway {

    /**
     * 签发凭证。
     *
     * @param orderId        预约单主键
     * @param credentialType 凭证类型，取值同 CredentialTypeEnum 的 code：
     *                      visitor_pass / registration_ticket / service_voucher
     */
    void issue(Long orderId, String credentialType);

    /**
     * 撤销凭证。
     *
     * @param orderId 预约单主键
     * @param reason  撤销原因，落凭证的 revoke_reason 便于审计
     */
    void revoke(Long orderId, String reason);

    /**
     * 撤销旧码并重新签发（改约与受约人改期时）。
     *
     * @param orderId        预约单主键
     * @param credentialType 凭证类型
     * @param reason         重签原因
     */
    void reissue(Long orderId, String credentialType, String reason);
}
