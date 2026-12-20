package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_asset_acceptance")
public class AssetAcceptancePO extends AssetBasePO {

    private String acceptanceNo;
    private Long orderId;
    private String orderNo;
    private LocalDateTime acceptDate;
    private Long acceptorId;
    private String acceptorName;
    private Integer itemCount;
    private String createdAssetIds;
    private String status;
    private String remark;
}