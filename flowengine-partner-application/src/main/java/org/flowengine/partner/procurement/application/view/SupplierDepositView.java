package org.flowengine.partner.procurement.application.view;

import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;

/**
 * 供应商本人保证金投影（契约 06 卷 §6.6，附录 A SupplierDepositView）：经报名关联，仅本人。
 *
 * @author chenweihua
 * @date 2026-11-17
 */
@Data
@Accessors(chain = true)
public class SupplierDepositView {

    private String depositId;
    private String registrationId;
    private String lotId;
    private String projectName;
    private String method;
    private BigDecimal amount = BigDecimal.ZERO;
    private BigDecimal capRatio = BigDecimal.ZERO;
    private String status;
    private String paidAt;
    private String refundDueAt;
    private String refundedAt;
    private BigDecimal interest = BigDecimal.ZERO;
}