package org.flowengine.asset.application.vo;

import lombok.Data;

/** 出参；ID 一律字符串，避免雪花 ID 在浏览器丢精度。 */
@Data
public class BomItemVO {

    private String id;
    private String bomId;
    private String assetId;
    private Integer level;
    private String partNo;
    private String partName;
    private Integer qtyPerParent;
    private String unit;
    private String makeBuy;
    private String isCritical;
    private String criticality;
    private String supplier;
    private Integer leadTimeDays;
    private String substitute;
    private String remark;
    private Integer sortOrder;
}
