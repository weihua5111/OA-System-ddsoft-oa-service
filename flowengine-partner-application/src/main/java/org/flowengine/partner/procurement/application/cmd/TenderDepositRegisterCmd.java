package org.flowengine.partner.procurement.application.cmd;

import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;

/**
 * 保证金缴纳入参（契约 06 卷 §6.5.2 POST /partner/procurement/deposit/register）。
 * 20261117-chenweihua：amount 万元，上限=项目估算价×2%；paidAt 缴纳时间戳。
 */
@Data
@Accessors(chain = true)
public class TenderDepositRegisterCmd {
    private Long registrationId;
    private String method;
    private BigDecimal amount;
    private String paidAt;
}