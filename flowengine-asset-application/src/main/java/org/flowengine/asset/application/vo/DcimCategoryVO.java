package org.flowengine.asset.application.vo;

import lombok.Data;
import java.math.BigDecimal;

/** DCIM 设备品类字典 出参；ID 与日期统一转字符串，避免精度丢失。 */
@Data
public class DcimCategoryVO {
    private String id;
    private String delFlag;
    private Integer revision;
    private String categoryCode;
    private String categoryName;
    private Integer uDefault;
    private BigDecimal powerDefaultKw;
    private String remark;
}
