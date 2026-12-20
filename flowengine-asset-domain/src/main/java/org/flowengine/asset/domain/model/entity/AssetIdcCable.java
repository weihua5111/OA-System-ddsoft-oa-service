package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;

/** 端口线缆；两端端口 ID，删除资产时容错不级联；纯领域对象，无框架注解。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AssetIdcCable extends AssetBaseEntity {

    private Long fromPortId;
    private Long toPortId;
    private String cableType;
    private BigDecimal lengthM;
    private String status;
}
