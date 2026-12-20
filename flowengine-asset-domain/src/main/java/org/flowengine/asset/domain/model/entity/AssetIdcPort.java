package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;


/** 设备端口；端口与线缆解耦，线缆按端口 ID 引用；纯领域对象，无框架注解。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AssetIdcPort extends AssetBaseEntity {

    private Long assetId;
    private String portName;
    private String portType;
    private String speed;
    private String mac;
    private String status;
}
