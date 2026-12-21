package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;

/** DCIM 设备品类字典；预置品类供各页统一取用，避免前端硬编码分类；不重建既有资产分类树；纯领域对象，无框架注解。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class DcimCategory extends AssetBaseEntity {
    private String categoryCode;
    private String categoryName;
    private Integer uDefault;
    private BigDecimal powerDefaultKw;
    private String remark;
}
