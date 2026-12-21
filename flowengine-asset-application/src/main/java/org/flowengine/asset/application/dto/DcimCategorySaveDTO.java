package org.flowengine.asset.application.dto;

import java.math.BigDecimal;
/** DCIM 设备品类字典 写操作入参；record 只做入参，不带业务行为。 */
public record DcimCategorySaveDTO(String categoryCode, String categoryName, Integer uDefault, BigDecimal powerDefaultKw, String remark) {
}
