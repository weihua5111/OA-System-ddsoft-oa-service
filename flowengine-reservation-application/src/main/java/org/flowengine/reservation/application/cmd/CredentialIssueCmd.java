package org.flowengine.reservation.application.cmd;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 凭证签发命令。
 * 20261007-chenweihua：P5 与 A3 的解耦点——签发不直接依赖订单实体，
 * A3 在订单通过审批/支付后组装本命令调用 {@code CredentialApplicationService.issue}。
 * 明文姓名/证件号不进命令（合规基线：不落 token/qrPayload）。
 */
@Data
public class CredentialIssueCmd {

    private Long orderId;

    /** visitor_pass / registration_ticket / service_voucher */
    private String credentialType;

    /** dynamic（默认）/ static_inline */
    private String qrMode;

    /** once 一次性核销（默认）/ auto 可重复 */
    private String consumeMode;

    private LocalDateTime validFrom;
    private LocalDateTime validTo;

    /** 可通行/适用区域 JSON 字符串（最小权限，允许为空） */
    private String zones;

    /** 绑定核验门禁点，可空 */
    private Long bindGateId;

    /** 动态码刷新周期（秒），空取默认 60 */
    private Integer dynamicRefreshSec;

    /** 签发人 */
    private Long issuerId;
}
