package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_asset_webhook_subscription")
public class AssetWebhookSubPO extends AssetBasePO {

    private String subName;
    private String eventTypes;
    private String endpointUrl;
    private String secret;
    private String status;
    private LocalDateTime lastPushAt;
    private Integer failCount;
    private String remark;
}