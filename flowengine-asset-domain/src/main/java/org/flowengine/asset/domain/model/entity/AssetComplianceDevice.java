package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDate;

/** 专项台账；type 区分计量/特种/安全附件，专属合规字段独立存放；纯领域对象，无框架注解。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AssetComplianceDevice extends AssetBaseEntity {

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