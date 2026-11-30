package org.flowengine.partner.procurement.application.view;

import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;

/**
 * 结果公示投影（契约 06 卷 §6.6，附录 A PublicResult）。
 * daysLeft 公示剩余天数向上取整 ≥0；objectionCount 只给数量不给内容；不含内部废标原因。
 *
 */
@Data
@Accessors(chain = true)
public class PublicResult {

    private String awardId;
    private String lotId;
    private String projectName;
    private String lotTitle;
    private String candidateName;
    private BigDecimal awardAmount = BigDecimal.ZERO;
    private String publicityStart;
    private String publicityEnd;
    private String status;
    private Integer daysLeft = 0;
    private Integer objectionCount = 0;
}