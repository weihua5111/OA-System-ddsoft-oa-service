package org.flowengine.asset.application.vo;

import lombok.Data;

/** 出参；ID 一律字符串，避免雪花 ID 在浏览器丢精度。 */
@Data
public class SparePartVO {

    private String id;
    private String partCode;
    private String partName;
    private String spec;
    private String unit;
    private String category;
    private String abc;
    private String isCritical;
    private java.math.BigDecimal price;
    private Integer leadTimeDays;
    private Integer onHand;
    private Integer reserved;
    private Integer safetyStock;
    private Integer reorderPoint;
    private String location;
    private String lastTxnDate;
    private Integer revision;
}
