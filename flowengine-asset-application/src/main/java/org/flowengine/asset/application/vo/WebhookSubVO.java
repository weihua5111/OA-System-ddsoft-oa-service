package org.flowengine.asset.application.vo;

import lombok.Data;

/** 出参；ID 一律字符串，避免雪花 ID 在浏览器丢精度。 */
@Data
public class WebhookSubVO {

    private String id;
    private String subName;
    private String eventTypes;
    private String endpointUrl;
    private String secret;
    private String status;
    private String lastPushAt;
    private Integer failCount;
    private String remark;
    private Integer revision;
}
