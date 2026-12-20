package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDate;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_asset_compliance_device")
public class AssetComplianceDevicePO extends AssetBasePO {

    private String deviceNo;
    private Long assetId;
    private String assetNo;
    private String deviceName;
    private String deviceType;
    private String spec;
    private Integer cycleMonth;
    private LocalDate lastVerifyDate;
    private LocalDate nextVerifyDate;
    private String certNo;
    private String verifyOrg;
    private Long custodianId;
    private String status;
    private String remark;
}