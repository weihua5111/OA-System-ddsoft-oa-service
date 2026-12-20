package org.flowengine.asset.application.vo;

import lombok.Data;

/** 出参；ID 一律字符串，避免雪花 ID 在浏览器丢精度。 */
@Data
public class IntegrationConfigVO {

    private String id;
    private String configCode;
    private String configName;
    private String integrationType;
    private String endpointUrl;
    private String authConfig;
    private String status;
    private String remark;
    private Integer revision;
}
