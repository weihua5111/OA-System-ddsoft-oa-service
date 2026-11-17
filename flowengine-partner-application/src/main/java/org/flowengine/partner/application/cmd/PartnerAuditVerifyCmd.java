package org.flowengine.partner.application.cmd;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 验证发现项入参（契约 05 卷 §5.7 POST /partner/audit/finding/{id}/verify，真源 demo/audit.ts VerifyInput）。
 * 20261116-chenweihua：id 走路径；verifier 必填且不得与整改责任人相同；pass=true 通过置 verified，
 * pass=false 退回 open 并清空 rectifyNote。
 */
@Data
@Accessors(chain = true)
public class PartnerAuditVerifyCmd {

    /** 验证人（必填，不得与整改责任人相同） */
    private String verifier;

    /** 是否通过：true 验证通过 / false 退回整改 */
    private Boolean pass;
}