package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;
import java.time.LocalDate;

/** DCIM 设备扩展；只存 IDC 专有属性并按 asset_id 关联既有资产卡片，避免重复建台账；纯领域对象，无框架注解。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class DcimDeviceExt extends AssetBaseEntity {
    private Long assetId;
    private String code;
    private String name;
    private String category;
    private String categoryCode;
    private String brand;
    private String model;
    private String serialNo;
    private String mgmtIp;
    private String bmcIp;
    private String businessSystem;
    private String department;
    private String status;
    private String owner;
    private String location;
    private Long rackId;
    private Integer uStart;
    private Integer uCount;
    private BigDecimal powerKw;
    private BigDecimal weightKg;
    private LocalDate warrantyEnd;
    private String contractNo;
    private String supplier;
    private LocalDate purchaseDate;
    private String labelNo;
    private String criticality;
    private Long maintContractId;
}
