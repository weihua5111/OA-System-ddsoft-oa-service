package org.flowengine.asset.application.vo;

import lombok.Data;
import java.math.BigDecimal;

/** 出参；ID 与数值口径统一转字符串/原值，避免精度丢失。 */
@Data
public class IdcTopoNodeVO {

    private String assetId;
    private BigDecimal posX;
    private BigDecimal posY;
    private String status;
    private String id;
    private String delFlag;
    private Integer revision;
}
