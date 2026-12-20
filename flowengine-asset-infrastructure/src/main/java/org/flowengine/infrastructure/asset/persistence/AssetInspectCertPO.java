package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDate;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_asset_inspection_certificate")
public class AssetInspectCertPO extends AssetBasePO {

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