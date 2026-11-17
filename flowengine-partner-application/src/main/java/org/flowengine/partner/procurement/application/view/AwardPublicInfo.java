package org.flowengine.partner.procurement.application.view;

import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;

/**
 * 定标结果公开内联形状（契约 06 卷 §6.6，附录 A）：只给中标人、金额、公示期与状态。
 *
 * @author chenweihua
 * @date 2026-11-17
 */
@Data
@Accessors(chain = true)
public class AwardPublicInfo {

    private String supplierName;
    private BigDecimal awardAmount = BigDecimal.ZERO;
    private String publicityEnd;
    private String status;
}