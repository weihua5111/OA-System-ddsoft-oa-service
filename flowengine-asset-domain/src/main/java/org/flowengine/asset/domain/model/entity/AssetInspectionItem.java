package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

/** 点检项定义；挂在计划下，上下限以字符串存避免数值口径丢失；纯领域对象，无框架注解。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AssetInspectionItem extends AssetBaseEntity {

    private Long planId;
    private String itemName;
    private String standardValue;
    private String lowerLimit;
    private String upperLimit;
    private String unit;
    private Integer sortOrder;
}