package org.flowengine.asset.application.vo;

import lombok.Data;
import java.math.BigDecimal;

/** DCIM 设备扩展 出参；ID 与日期统一转字符串，避免精度丢失。 */
@Data
public class DcimDeviceExtVO {
    private String id;
    private String delFlag;
    private Integer revision;
    private String assetId;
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
    private String rackId;
    private Integer uStart;
    private Integer uCount;
    private BigDecimal powerKw;
    private BigDecimal weightKg;
    private String warrantyEnd;
    private String contractNo;
    private String supplier;
    private String purchaseDate;
    private String labelNo;
    private String criticality;
    private String maintContractId;
}
