package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_asset_label")
public class LabelPO extends AssetBasePO {

    private Long assetId;
    private String labelNo;
    private String labelType;
    private String isPrimary;
    private String status;
    private String reason;
    private String qrPayload;
}
