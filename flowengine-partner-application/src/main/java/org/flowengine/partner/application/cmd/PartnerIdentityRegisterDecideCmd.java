package org.flowengine.partner.application.cmd;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 门户注册审批入参（契约 05 卷 §5.6 POST /partner/identity/register/{id}/decide，{ passed, option? }）。
 * 20261116-chenweihua：真源 demo/identity.ts decideRegister(id, passed, option)；option={reason?, reviewer?}。
 * 驳回必填理由；reviewer 缺省当前登录态 PartnerAudit（demo 硬编码「准入审核员」改登录态）。
 */
@Data
@Accessors(chain = true)
public class PartnerIdentityRegisterDecideCmd {

    /** 审批结论：true 通过 / false 驳回 */
    private Boolean passed;

    /** 审批选项（理由/审核人） */
    private Option option;

    @Data
    @Accessors(chain = true)
    public static class Option {

        /** 理由（驳回必填；通过可空，缺省结论「资料齐全，核验通过，已入库」） */
        private String reason;

        /** 审核人（缺省当前登录态） */
        private String reviewer;
    }
}