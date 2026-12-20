package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;


/** 机柜 U 位占用；同机柜 u_start 唯一，释放走逻辑删；纯领域对象，无框架注解。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AssetIdcRackUnit extends AssetBaseEntity {

    private Long rackId;
    private Integer uStart;
    private Integer uCount;
    private Long assetId;
    private String deviceName;
    private String status;
}
