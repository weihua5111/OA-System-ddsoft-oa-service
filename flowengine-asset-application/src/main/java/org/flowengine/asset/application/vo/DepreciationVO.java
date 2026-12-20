package org.flowengine.asset.application.vo;

import lombok.Data;
import java.math.BigDecimal;

/** 出参；ID 一律字符串，避免雪花 ID 在浏览器丢精度。 */
@Data
public class DepreciationVO {

    private String id;
    private String period;
    private String assetId;
    private String assetNo;
    private String assetName;
    private String method;
    private BigDecimal originalValue;
    private Integer usefulLife;
    private Integer usedMonths;
    private BigDecimal periodAmount;
    private BigDecimal accumulatedBefore;
    private BigDecimal accumulatedAfter;
    private BigDecimal netValue;
    private BigDecimal tailAdjust;
    private String voucherNo;
    private String postStatus;
    private String calcNote;
    private Integer revision;
}
