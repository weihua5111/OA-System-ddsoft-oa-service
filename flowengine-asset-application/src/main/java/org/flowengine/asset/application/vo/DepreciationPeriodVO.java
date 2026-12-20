package org.flowengine.asset.application.vo;

import lombok.Data;
import java.math.BigDecimal;

/** 出参；ID 一律字符串，避免雪花 ID 在浏览器丢精度。 */
@Data
public class DepreciationPeriodVO {

    private String id;
    private String period;
    private String periodStart;
    private String periodEnd;
    private String status;
    private Integer assetCount;
    private BigDecimal totalAmount;
    private String voucherNo;
    private String closeTime;
    private String remark;
    private Integer revision;
}
