package org.flowengine.partner.procurement.application.cmd;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 资格审查入参（契约 06 卷 §6.5.2 POST /partner/procurement/registration/qualify）。
 * 20261117-chenweihua：passed 是否通过；不通过必须写明 reason。
 */
@Data
@Accessors(chain = true)
public class TenderRegistrationQualifyCmd {
    private Long id;
    private Boolean passed;
    private String reason;
}