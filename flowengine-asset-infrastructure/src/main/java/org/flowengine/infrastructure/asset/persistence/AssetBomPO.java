package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDate;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_asset_bom")
public class AssetBomPO extends AssetBasePO {

    private Long assetId;
    private String assetNo;
    private Integer revisionNo = 1;
    private String status = "DRAFT";
    private String changeReason;
    private LocalDate effectiveDate;
}
