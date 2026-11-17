package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 价盘绑定返利政策入参（契约 03 卷 §3.4 POST /partner/pricebook/{id}/bind-policy）。
 * 20261116-chenweihua：价盘 id 走路径参数；只能绑定生效中的政策。
 */
@Data
public class PartnerPriceBindPolicyCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 返利政策 id（必带） */
    private Long policyId;
}
