package org.flowengine.partner.procurement.application.cmd;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 对外报名入参（契约 06 卷 §6.5.2 POST /partner/procurement/registration/apply）。
 * 20261117-chenweihua：lotId 标段、supplierId 供应商；校验序见服务层。
 */
@Data
@Accessors(chain = true)
public class TenderRegistrationApplyCmd {
    private Long lotId;
    private Long supplierId;
}