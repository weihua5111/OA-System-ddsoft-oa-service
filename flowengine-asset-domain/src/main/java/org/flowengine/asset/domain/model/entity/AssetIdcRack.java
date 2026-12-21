package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;

/** IDC 机柜；U 位容量与已用 U 位分离，分配时应用层校验不超容量；纯领域对象，无框架注解。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AssetIdcRack extends AssetBaseEntity {

    private String rackCode;
    private String rackName;
    private Long locationId;
    private Integer uTotal;
    private BigDecimal powerLimitKw;
    private Integer usedU;
    private BigDecimal weightLimitKg;
    private String rowNo;
    private Integer colNo;
    private String orientation;
    private String status;
    private String remark;
}
