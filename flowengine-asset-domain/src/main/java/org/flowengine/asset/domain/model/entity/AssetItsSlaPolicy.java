package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;


/** SLA 策略；响应/解决/升级时限按优先级与站点匹配；纯领域对象，无框架注解。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AssetItsSlaPolicy extends AssetBaseEntity {

    private String policyName;
    private String priority;
    private String site;
    private String bizLine;
    private Integer responseMin;
    private Integer resolveMin;
    private Integer escalateMin;
    private String escalateTo;
    private String status;
}
