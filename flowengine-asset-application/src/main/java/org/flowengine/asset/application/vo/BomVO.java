package org.flowengine.asset.application.vo;

import lombok.Data;

/** 出参；ID 一律字符串，避免雪花 ID 在浏览器丢精度。 */
@Data
public class BomVO {

    private String id;
    private String assetId;
    private String assetNo;
    private Integer revisionNo;
    private String status;
    private String changeReason;
    private String effectiveDate;
    private Integer revision;
    private java.util.List<BomItemVO> items;
}
