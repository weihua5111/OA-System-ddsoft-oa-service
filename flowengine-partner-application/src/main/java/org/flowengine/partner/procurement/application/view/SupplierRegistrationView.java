package org.flowengine.partner.procurement.application.view;

import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;

/**
 * 供应商本人报名投影（契约 06 卷 §6.6，附录 A SupplierRegistrationView）。
 * 20261117-chenweihua：仅本人报名；channel 转文案；rejectReason 仅本人可见；聚合保证金状态/金额/占比。
 *
 * @author chenweihua
 * @date 2026-11-17
 */
@Data
@Accessors(chain = true)
public class SupplierRegistrationView {

    private String registrationId;
    private String lotId;
    private String projectName;
    private String lotTitle;
    private String status;
    private String appliedAt;
    private String channel;
    private String rejectReason;
    private String depositStatus;
    private BigDecimal depositAmount = BigDecimal.ZERO;
    private BigDecimal depositCapRatio = BigDecimal.ZERO;
}