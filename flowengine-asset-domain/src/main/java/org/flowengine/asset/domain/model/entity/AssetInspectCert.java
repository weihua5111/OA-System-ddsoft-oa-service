package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDate;

/** 检定记录与证书；一设备多条历史，按检定日期追溯；纯领域对象，无框架注解。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AssetInspectCert extends AssetBaseEntity {

    private Long deviceId;
    private String deviceNo;
    private String certNo;
    private String certType;
    private Long certFileId;
    private LocalDate issueDate;
    private LocalDate expireDate;
    private String verifyOrg;
    private String verifyResult;
    private Long operatorId;
    private String remark;
}