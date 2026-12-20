package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDateTime;

/** Webhook 订阅；事件类型逗号分隔，回调失败累计便于运维排查；纯领域对象，无框架注解。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AssetWebhookSub extends AssetBaseEntity {

    private String subName;
    private String eventTypes;
    private String endpointUrl;
    private String secret;
    private String status;
    private LocalDateTime lastPushAt;
    private Integer failCount;
    private String remark;
}