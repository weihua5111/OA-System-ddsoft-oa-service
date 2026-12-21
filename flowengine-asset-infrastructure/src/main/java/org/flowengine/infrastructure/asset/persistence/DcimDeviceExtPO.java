package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_dcim_device_ext")
public class DcimDeviceExtPO extends AssetBasePO {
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
