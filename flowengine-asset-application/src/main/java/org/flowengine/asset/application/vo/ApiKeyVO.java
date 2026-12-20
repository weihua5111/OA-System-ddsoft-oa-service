package org.flowengine.asset.application.vo;

import lombok.Data;

/** 出参；ID 一律字符串，避免雪花 ID 在浏览器丢精度。 */
@Data
public class ApiKeyVO {

    private String id;
    private String accessKey;
    private String secretHash;
    private String keyName;
    private String status;
    private String scopes;
    private String lastUsedAt;
    private String expireAt;
    private String remark;
    private Integer revision;
}
